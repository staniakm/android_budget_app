package com.example.internetapi.ui

import com.example.internetapi.config.formatQuantity
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.longClick
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.assertHasClickAction
import java.util.concurrent.ConcurrentHashMap
import java.time.LocalDate
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsDisplayed
import android.app.Activity
import android.content.Context
import org.junit.Assert.assertTrue
import kotlin.math.abs
import java.util.Locale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.hasClickAction
import android.content.Intent
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.click
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.geometry.Offset
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.internetapi.R
import com.example.internetapi.ui.viewModel.InvoiceViewModel
import com.example.internetapi.repository.InvoiceRepository
import com.example.internetapi.models.UpdateInvoiceAccountRequest
import com.example.internetapi.models.NewInvoiceRequest
import com.example.internetapi.models.CreateInvoiceResponse
import com.example.internetapi.api.InvoiceApiHelper
import com.example.internetapi.api.AccountApiHelper
import com.example.internetapi.api.BudgetApiHelper
import com.example.internetapi.config.AccountHolder
import com.example.internetapi.config.formatMoney
import com.example.internetapi.global.MonthSelector
import com.example.internetapi.models.Account
import com.example.internetapi.models.AccountIncome
import com.example.internetapi.models.AccountIncomeRequest
import com.example.internetapi.models.AccountInvoice
import com.example.internetapi.models.AccountOperation
import com.example.internetapi.models.Budget
import com.example.internetapi.models.IncomeType
import com.example.internetapi.models.InvoiceDetails
import com.example.internetapi.models.MonthBudget
import com.example.internetapi.models.TransferMoneyRequest
import com.example.internetapi.models.UpdateAccountRequest
import com.example.internetapi.models.UpdateAccountResponse
import com.example.internetapi.models.UpdateBudgetRequest
import com.example.internetapi.models.UpdateBudgetResponse
import com.example.internetapi.repository.AccountRepository
import com.example.internetapi.repository.BudgetRepository
import com.example.internetapi.ui.viewModel.AccountViewModel
import com.example.internetapi.ui.viewModel.BudgetViewModel
import kotlinx.coroutines.CompletableDeferred
import okhttp3.ResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.Response
import java.math.BigDecimal
import java.util.concurrent.CopyOnWriteArrayList

private const val TIMEOUT = 5_000L
private const val ACCOUNT_ID = 2
private const val ACTIONS = "Dodaj"
private const val MORE = "Więcej"
private const val NO_ACCOUNTS = "Brak kont"
private const val NO_INCOMES = "Brak przychodów w tym miesiącu"
private const val NO_EXPENSES = "Brak wydatków w tym miesiącu"

/** Opens the menu of the floating button of the account details and picks one action. */
private fun ComposeContentTestRule.chooseAction(label: String) {
    onNodeWithContentDescription(ACTIONS).performClick()
    onNodeWithText(label).performClick()
    waitForIdle()
}

/** Runs the accounts list on a fake API helper, so no server is contacted. */
@RunWith(AndroidJUnit4::class)
class ClientFixesAccountScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val accounts = ClientFixesAccounts()
    private val lifecycle = TestLifecycle()
    private val results = RecordingResultRegistry()
    private val openedDetails = CopyOnWriteArrayList<Int>()

    @Before
    fun openScreen() {
        MonthSelector.month = 0
        accounts.accounts = listOf(account("Main", "100.00"))
        val viewModel = AccountViewModel(AccountRepository(accounts))
        composeRule.runOnUiThread { lifecycle.move(Lifecycle.State.RESUMED) }
        composeRule.setContent {
            CompositionLocalProvider(
                LocalLifecycleOwner provides lifecycle,
                LocalActivityResultRegistryOwner provides results
            ) {
                MaterialTheme {
                    AccountScreen(
                        viewModel = viewModel,
                        onOpenDetails = { openedDetails += it.id },
                        onOpenEdit = { _, launcher -> launcher.launch(Intent()) }
                    )
                }
            }
        }
        composeRule.waitForText("Main")
        composeRule.waitForIdle()
    }

    @After
    fun resetGlobals() {
        MonthSelector.month = 0
        AccountHolder.accounts = mutableListOf()
    }

    @Test
    fun entry_loadsAccountsOnce() {
        assertEquals(1, accounts.loads)
    }

    @Test
    fun content_hasNoHeading() {
        composeRule.onNodeWithText("Konta").assertDoesNotExist()
    }

    @Test
    fun card_showsNameBalanceAndSumsAsSeparateTexts() {
        listOf("Main", "Stan konta", money("100.00"), "Przychód: ${money("0")}", "Wydatki: ${money("0")}")
            .forEach { composeRule.onNodeWithText(it, useUnmergedTree = true).assertIsDisplayed() }
    }

    @Test
    fun editButton_isAnIconWhichDoesNotOpenTheDetails() {
        val edit = context.getString(R.string.edit_account_btn_text)
        composeRule.onNodeWithText(edit, useUnmergedTree = true).assertDoesNotExist()

        composeRule.onNodeWithContentDescription(edit).assertHasClickAction().performClick()

        composeRule.waitUntil(TIMEOUT) { results.launched.size == 1 }
        assertEquals(emptyList<Int>(), openedDetails.toList())
    }

    @Test
    fun cardTap_opensTheDetails() {
        composeRule.onNodeWithText("Main").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(ACCOUNT_ID), openedDetails.toList())
        assertEquals(0, results.launched.size)
    }

    @Test
    fun resume_reloadsAccountsOnce() {
        val before = accounts.loads

        composeRule.pauseAndResume(lifecycle)

        assertEquals(before + 1, accounts.loads)
    }

    @Test
    fun reloadAfterEdit_showsNewerServerValues() {
        composeRule.onNodeWithContentDescription(context.getString(R.string.edit_account_btn_text)).performClick()
        composeRule.waitUntil(TIMEOUT) { results.launched.size == 1 }
        composeRule.runOnUiThread { lifecycle.move(Lifecycle.State.STARTED) }
        accounts.accounts = listOf(account("Edited", "150.00"))
        composeRule.runOnUiThread {
            val data = Intent().putExtra(
                "result",
                UpdateAccountResponse(ACCOUNT_ID.toLong(), "Edited", BigDecimal("150.00"))
            )
            results.dispatchResult(results.launched.single(), Activity.RESULT_OK, data)
            lifecycle.move(Lifecycle.State.RESUMED)
        }
        composeRule.waitForText("Edited")

        accounts.accounts = listOf(account("Renamed later", "175.00"))
        composeRule.pauseAndResume(lifecycle)

        composeRule.waitForText("Renamed later")
        composeRule.onNodeWithText("Stan konta", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText(money("175.00"), useUnmergedTree = true).assertExists()
    }

    private fun account(name: String, amount: String) =
        Account(ACCOUNT_ID, name, BigDecimal(amount), BigDecimal.ZERO, BigDecimal.ZERO)
}

/** Runs the account details on a fake API helper, so no server is contacted. */
@RunWith(AndroidJUnit4::class)
class ClientFixesAccountDetailsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val accounts = ClientFixesAccounts()
    private val lifecycle = TestLifecycle()
    private val openedIncome = CopyOnWriteArrayList<String>()
    private val openedOutcome = CopyOnWriteArrayList<String>()
    private val openedRegister = CopyOnWriteArrayList<Unit>()

    @Before
    fun prepare() {
        MonthSelector.month = 0
        accounts.accounts = serverAccounts("321.50", "45.25")
    }

    @After
    fun resetGlobals() {
        MonthSelector.month = 0
    }

    @Test
    fun entry_loadsOperationsOnce() {
        openScreen()

        assertEquals(1, accounts.operationLoads)
    }

    @Test
    fun resume_reloadsOperationsOnce() {
        openScreen()
        val before = accounts.operationLoads

        composeRule.pauseAndResume(lifecycle)

        assertEquals(before + 1, accounts.operationLoads)
    }

    @Test
    fun sums_comeFromTheMatchingAccountAndArePassedToDetails() {
        openScreen()

        assertSums("321.50", "45.25")
        composeRule.onNodeWithText(money("321.50")).performClick()
        composeRule.onNodeWithText(money("45.25")).performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(money("321.50")), openedIncome.toList())
        assertEquals(listOf(money("45.25")), openedOutcome.toList())
    }

    @Test
    fun sums_showPlaceholdersUntilAccountsLoad() {
        val gate = CompletableDeferred<Unit>().also { accounts.gate = it }
        openScreen()
        assertPlaceholders()
        composeRule.onNodeWithText(INCOME_PLACEHOLDER).performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(INCOME_PLACEHOLDER), openedIncome.toList())

        gate.complete(Unit)

        assertSums("321.50", "45.25")
    }

    @Test
    fun sums_updateAfterResume() {
        openScreen()
        assertSums("321.50", "45.25")

        accounts.accounts = serverAccounts("400.00", "60.00")
        composeRule.pauseAndResume(lifecycle)

        assertSums("400.00", "60.00")
    }

    @Test
    fun sums_updateAfterAddingIncome() {
        openScreen()
        assertSums("321.50", "45.25")
        accounts.accountsAfterIncome = serverAccounts("371.50", "45.25")

        composeRule.chooseAction(context.getString(R.string.add_income))
        composeRule.waitForText("Salary")
        composeRule.onNode(hasSetTextAction() and hasText(context.getString(R.string.label_value)))
            .performTextReplacement("50")
        composeRule.onNodeWithText(context.getString(R.string.ok))
            .performSemanticsAction(SemanticsActions.OnClick)

        composeRule.waitUntil(TIMEOUT) { accounts.addedIncome.size == 1 }
        assertSums("371.50", "45.25")
    }

    @Test
    fun accountsFailure_keepsPlaceholders() {
        accounts.failure = true
        openScreen()

        assertPlaceholders()
    }

    @Test
    fun missingAccount_keepsPlaceholders() {
        accounts.accounts = listOf(otherAccount())
        openScreen()

        assertPlaceholders()
    }

    @Test
    fun failedReload_keepsLastLoadedSums() {
        openScreen()
        assertSums("321.50", "45.25")

        accounts.failure = true
        composeRule.pauseAndResume(lifecycle)

        assertSums("321.50", "45.25")
    }

    @Test
    fun reloadWithoutTheAccount_keepsLastLoadedSums() {
        openScreen()
        assertSums("321.50", "45.25")

        accounts.accounts = listOf(otherAccount())
        composeRule.pauseAndResume(lifecycle)

        assertSums("321.50", "45.25")
    }

    @Test
    fun summary_showsTheBalanceOfTheMatchingAccount() {
        openScreen()

        composeRule.waitForText(money("100.00"))
        composeRule.onNodeWithText("Saldo", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText(money("100.00"), useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText(money("500.00")).assertDoesNotExist()
    }

    @Test
    fun balance_isADashUntilLoaded() {
        val gate = CompletableDeferred<Unit>().also { accounts.gate = it }
        openScreen()
        composeRule.onNodeWithText("Saldo", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("—", useUnmergedTree = true).assertExists()

        gate.complete(Unit)

        composeRule.waitForText(money("100.00"))
        composeRule.onNodeWithText("—", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun balance_staysADashWithoutTheAccount() {
        accounts.accounts = listOf(otherAccount())
        openScreen()

        composeRule.onNodeWithText("—", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText(money("500.00")).assertDoesNotExist()
    }

    @Test
    fun sums_areSideBySideBelowTheBalance() {
        openScreen()
        assertSums("321.50", "45.25")

        fun bounds(text: String) =
            composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val balance = bounds(money("100.00"))
        val income = bounds(context.getString(R.string.income))
        val outcome = bounds(context.getString(R.string.outcome))
        val incomeValue = bounds(money("321.50"))
        val outcomeValue = bounds(money("45.25"))
        assertTrue(balance.bottom <= income.top)
        assertEquals(income.top, outcome.top, 1f)
        assertEquals(incomeValue.top, outcomeValue.top, 1f)
        assertTrue(income.bottom <= incomeValue.top)
        assertTrue(outcome.bottom <= outcomeValue.top)
        assertTrue(maxOf(income.right, incomeValue.right) <= minOf(outcome.left, outcomeValue.left))
    }

    @Test
    fun sumLabels_openTheirDetails() {
        openScreen()
        assertSums("321.50", "45.25")

        composeRule.onNodeWithText(context.getString(R.string.income)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.outcome)).performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(money("321.50")), openedIncome.toList())
        assertEquals(listOf(money("45.25")), openedOutcome.toList())
    }

    @Test
    fun actions_areInAMenuOfTheFloatingButton() {
        openScreen()
        actionLabels().forEach { composeRule.onNodeWithText(it).assertDoesNotExist() }

        composeRule.onNodeWithContentDescription(ACTIONS).assertIsDisplayed().performClick()

        actionLabels().forEach {
            composeRule.onNode(hasText(it) and hasAnyAncestor(isPopup())).assertIsDisplayed()
        }
    }

    @Test
    fun addInvoiceAction_opensTheRegisterAndClosesTheMenu() {
        openScreen()

        composeRule.chooseAction(context.getString(R.string.add_invoice))

        assertEquals(1, openedRegister.size)
        actionLabels().forEach { composeRule.onNodeWithText(it).assertDoesNotExist() }
    }

    @Test
    fun addIncomeAction_opensItsDialogAndClosesTheMenu() {
        openScreen()

        composeRule.chooseAction(context.getString(R.string.add_income))

        composeRule.waitForDialog(context.getString(R.string.dialog_title_add_account_income))
        composeRule.onNode(isPopup()).assertDoesNotExist()
    }

    @Test
    fun transferAction_opensItsDialogAndClosesTheMenu() {
        openScreen()

        composeRule.chooseAction(context.getString(R.string.transfer_money))

        composeRule.waitForDialog(context.getString(R.string.dialog_title_transfer_money))
        composeRule.onNode(isPopup()).assertDoesNotExist()
    }

    private fun actionLabels() =
        listOf(R.string.add_invoice, R.string.add_income, R.string.transfer_money).map { context.getString(it) }

    private fun openScreen() {
        val viewModel = AccountViewModel(AccountRepository(accounts))
        composeRule.runOnUiThread { lifecycle.move(Lifecycle.State.RESUMED) }
        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycle) {
                MaterialTheme {
                    AccountDetailsScreen(
                        viewModel = viewModel,
                        accountId = ACCOUNT_ID,
                        accountName = "Main",
                        incomeSum = INCOME_PLACEHOLDER,
                        outcomeSum = OUTCOME_PLACEHOLDER,
                        failedIncomeTypeMessage = "Income types failed",
                        failedOperationsMessage = "Operations failed",
                        onOpenIncomeDetails = { openedIncome += it },
                        onOpenOutcomeDetails = { openedOutcome += it },
                        onOpenOutcomeRegister = { openedRegister += Unit },
                        onOpenInvoiceDetails = { _, _, _ -> },
                        logTag = "ClientFixesScreenTest",
                        onTransferMoney = { _, _ -> null },
                        onAddIncome = { value, date, description ->
                            viewModel.addIncome(
                                AccountIncomeRequest(ACCOUNT_ID, value, date.toString(), description)
                            )
                        }
                    )
                }
            }
        }
        composeRule.waitUntil(TIMEOUT) { accounts.operationLoads > 0 }
        composeRule.waitForIdle()
    }

    private fun assertSums(income: String, outcome: String) {
        composeRule.waitForText(money(income))
        composeRule.waitForText(money(outcome))
    }

    private fun assertPlaceholders() {
        composeRule.waitForIdle()
        composeRule.onNodeWithText(INCOME_PLACEHOLDER).assertExists()
        composeRule.onNodeWithText(OUTCOME_PLACEHOLDER).assertExists()
    }

    /** The other account comes first, so taking any account but the matching one is visible. */
    private fun serverAccounts(income: String, outcome: String) = listOf(
        otherAccount(),
        Account(ACCOUNT_ID, "Main", BigDecimal("100.00"), BigDecimal(outcome), BigDecimal(income))
    )

    private fun otherAccount() =
        Account(7, "Savings", BigDecimal("500.00"), BigDecimal("777.00"), BigDecimal("888.00"))

    private companion object {
        const val INCOME_PLACEHOLDER = "income placeholder"
        const val OUTCOME_PLACEHOLDER = "outcome placeholder"
    }
}

/** The transfer dialog of the account details, on a fake API helper. */
@RunWith(AndroidJUnit4::class)
class ClientFixesTransferDialogTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val accounts = ClientFixesAccounts()
    private val lifecycle = TestLifecycle()

    private val main = account(ACCOUNT_ID, "Main")
    private val savings = account(7, "Savings")
    private val cash = account(9, "Cash")

    @Before
    fun prepare() {
        MonthSelector.month = 0
        AccountHolder.accounts = mutableListOf()
        accounts.accounts = listOf(main, savings, cash)
    }

    @After
    fun resetGlobals() {
        AccountHolder.accounts = mutableListOf()
    }

    @Test
    fun preselectsTheFirstOtherLoadedAccount() {
        hold(main, cash, savings)
        openDialog()

        assertTarget("Savings")
        confirm()

        assertSentTo(7)
    }

    @Test
    fun emptyAccountHolder_stillPreselectsAnAccount() {
        openDialog()

        assertTarget("Savings")
        confirm()

        assertSentTo(7)
    }

    @Test
    fun accountsStillLoading_offerTheHeldOnesThenTheLoadedOnes() {
        val gate = CompletableDeferred<Unit>().also { accounts.gate = it }
        hold(main, account(11, "Held"))
        openDialog()
        assertTarget("Held")

        gate.complete(Unit)

        composeRule.waitUntil(TIMEOUT) { targetShows("Savings") }
    }

    @Test
    fun accountsFailedToLoad_offerTheHeldOnes() {
        accounts.failure = true
        hold(main, savings)
        openDialog()

        assertTarget("Savings")
        confirm()

        assertSentTo(7)
    }

    @Test
    fun tapInTheMiddleOfTheTarget_opensTheListWithoutTheSource() {
        hold(main, savings, cash)
        openDialog()

        tapTarget()

        composeRule.waitForText("Cash")
        // The one left is the name of the source account at the top of the dialog.
        composeRule.onNode(hasText("Main") and hasAnyAncestor(isPopup())).assertDoesNotExist()
        composeRule.onNode(hasText("Main") and hasAnyAncestor(isDialog())).assertExists()
        assertEquals(1, composeRule.onAllNodesWithText("Main").fetchSemanticsNodes().size)
    }

    @Test
    fun chosenAccount_isSent() {
        hold(main, savings, cash)
        openDialog()

        choose("Cash")
        assertTarget("Cash")
        confirm()

        assertSentTo(9)
    }

    @Test
    fun chosenAccount_staysWhenAccountsReload() {
        hold(main, savings, cash)
        openDialog()
        choose("Cash")
        val loads = accounts.loads

        accounts.accounts = listOf(main, account(12, "New"), savings, cash)
        composeRule.pauseAndResume(lifecycle)
        composeRule.waitUntil(TIMEOUT) { accounts.loads > loads }
        composeRule.waitForIdle()

        assertTarget("Cash")
        confirm()
        assertSentTo(9)
    }

    @Test
    fun noOtherAccount_showsMessageAndSendsNothing() {
        accounts.accounts = listOf(main)
        hold(main, account(11, "Removed"))
        openDialog()

        confirm()

        composeRule.waitForText(context.getString(R.string.error_no_target_account_selected))
        assertEquals(emptyList<TransferMoneyRequest>(), accounts.transfers.toList())
    }

    private fun account(id: Int, name: String) =
        Account(id, name, BigDecimal("100.00"), BigDecimal.ZERO, BigDecimal.ZERO)

    private fun hold(vararg held: Account) {
        AccountHolder.accounts = held.map { it.toSimpleAccount() }.toMutableList()
    }

    private fun openDialog() {
        val viewModel = AccountViewModel(AccountRepository(accounts))
        composeRule.runOnUiThread { lifecycle.move(Lifecycle.State.RESUMED) }
        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycle) {
                MaterialTheme {
                    AccountDetailsScreen(
                        viewModel = viewModel,
                        accountId = ACCOUNT_ID,
                        accountName = "Main",
                        incomeSum = "0",
                        outcomeSum = "0",
                        failedIncomeTypeMessage = "Income types failed",
                        failedOperationsMessage = "Operations failed",
                        onOpenIncomeDetails = {},
                        onOpenOutcomeDetails = {},
                        onOpenOutcomeRegister = {},
                        onOpenInvoiceDetails = { _, _, _ -> },
                        logTag = "ClientFixesScreenTest",
                        // The same guard as in the activity.
                        onTransferMoney = { value, target ->
                            if (value > BigDecimal.ZERO && target != ACCOUNT_ID) {
                                viewModel.transferMoney(TransferMoneyRequest(ACCOUNT_ID, value, target))
                            } else {
                                null
                            }
                        },
                        onAddIncome = { _, _, _ -> null }
                    )
                }
            }
        }
        composeRule.waitUntil(TIMEOUT) { accounts.operationLoads > 0 }
        composeRule.chooseAction(context.getString(R.string.transfer_money))
        composeRule.waitForDialog(context.getString(R.string.dialog_title_transfer_money))
    }

    private fun target() = composeRule.onNode(
        hasText(context.getString(R.string.label_target_account)) and hasAnyAncestor(isDialog())
    )

    private fun targetShows(name: String) = composeRule.onAllNodes(
        hasText(context.getString(R.string.label_target_account)) and hasText(name)
    ).fetchSemanticsNodes().isNotEmpty()

    private fun assertTarget(name: String) {
        composeRule.waitForIdle()
        target().assert(hasText(name))
    }

    /** A real touch, which the text field may consume, unlike a semantics click action. */
    private fun tapTarget() {
        target().performTouchInput { click(center) }
        composeRule.waitForIdle()
    }

    private fun choose(name: String) {
        tapTarget()
        composeRule.waitForText(name)
        composeRule.onNodeWithText(name).performClick()
        composeRule.waitForIdle()
    }

    private fun confirm() {
        composeRule.onNode(hasSetTextAction() and hasText(context.getString(R.string.label_value)))
            .performTextReplacement("50")
        composeRule.onNodeWithText(context.getString(R.string.ok))
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
    }

    private fun assertSentTo(target: Int) {
        assertEquals(
            listOf(TransferMoneyRequest(ACCOUNT_ID, BigDecimal("50"), target)),
            accounts.transfers.toList()
        )
    }
}

/** The description list of the add income dialog. */
@RunWith(AndroidJUnit4::class)
class ClientFixesIncomeDialogTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val accounts = ClientFixesAccounts()

    @Test
    fun tapInTheMiddleOfTheDescription_opensTheListAndTheChosenTypeIsSent() {
        accounts.accounts = listOf(Account(ACCOUNT_ID, "Main", BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ZERO))
        accounts.incomeTypes = listOf(IncomeType(1, "Salary"), IncomeType(2, "Refund"))
        openDialog()

        composeRule.onNode(hasText(context.getString(R.string.label_description)) and hasAnyAncestor(isDialog()))
            .performTouchInput { click(center) }
        composeRule.waitForText("Refund")
        composeRule.onNodeWithText("Refund").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction() and hasText(context.getString(R.string.label_value)))
            .performTextReplacement("50")
        composeRule.onNodeWithText(context.getString(R.string.ok))
            .performSemanticsAction(SemanticsActions.OnClick)

        composeRule.waitUntil(TIMEOUT) { accounts.addedIncome.size == 1 }
        assertEquals("Refund", accounts.addedIncome.single().incomeDescription)
    }

    private fun openDialog() {
        val viewModel = AccountViewModel(AccountRepository(accounts))
        composeRule.setContent {
            MaterialTheme {
                AccountDetailsScreen(
                    viewModel = viewModel,
                    accountId = ACCOUNT_ID,
                    accountName = "Main",
                    incomeSum = "0",
                    outcomeSum = "0",
                    failedIncomeTypeMessage = "Income types failed",
                    failedOperationsMessage = "Operations failed",
                    onOpenIncomeDetails = {},
                    onOpenOutcomeDetails = {},
                    onOpenOutcomeRegister = {},
                    onOpenInvoiceDetails = { _, _, _ -> },
                    logTag = "ClientFixesScreenTest",
                    onTransferMoney = { _, _ -> null },
                    onAddIncome = { value, date, description ->
                        viewModel.addIncome(AccountIncomeRequest(ACCOUNT_ID, value, date.toString(), description))
                    }
                )
            }
        }
        composeRule.waitUntil(TIMEOUT) { accounts.operationLoads > 0 }
        composeRule.chooseAction(context.getString(R.string.add_income))
        composeRule.waitForText("Salary")
    }
}

/** The change account dialog of an invoice, on fake API helpers. */
@RunWith(AndroidJUnit4::class)
class ClientFixesInvoiceAccountDialogTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val accounts = ClientFixesAccounts()
    private val invoices = ClientFixesInvoices()

    private val main = account(ACCOUNT_ID, "Main")
    private val savings = account(7, "Savings")

    /** An empty holder is what a restarted process has. */
    @Before
    fun prepare() {
        AccountHolder.accounts = mutableListOf()
        accounts.accounts = listOf(savings, main)
        accounts.invoices = listOf(AccountInvoice(31, "Groceries", "2026-01-15", BigDecimal("12.00"), "Main"))
    }

    @After
    fun resetGlobals() {
        AccountHolder.accounts = mutableListOf()
    }

    @Test
    fun emptyAccountHolder_selectsTheCurrentAccount() {
        openDialog()

        composeRule.waitUntil(TIMEOUT) { dialogShows("Main") }
    }

    @Test
    fun emptyAccountHolder_offersTheLoadedAccountsAndSendsTheChosenOne() {
        openDialog()

        choose(selected = "Main", target = "Savings")
        confirm()

        assertMovedTo(7)
    }

    @Test
    fun loadedAccounts_replaceTheHeldOnes() {
        hold(main, account(11, "Held"))
        openDialog()
        composeRule.waitForIdle()

        openList(selected = "Main")

        composeRule.waitForText("Savings")
        composeRule.onNodeWithText("Held").assertDoesNotExist()
    }

    @Test
    fun accountsStillLoading_offerTheHeldOnes() {
        val gate = CompletableDeferred<Unit>().also { accounts.gate = it }
        hold(main, account(11, "Held"))
        openDialog()

        choose(selected = "Main", target = "Held")
        confirm()

        assertMovedTo(11)
        gate.complete(Unit)
    }

    @Test
    fun accountsFailedToLoad_offerTheHeldOnes() {
        accounts.failure = true
        hold(main, account(11, "Held"))
        openDialog()

        choose(selected = "Main", target = "Held")
        confirm()

        assertMovedTo(11)
    }

    @Test
    fun accountsLoadedAfterTheDialogOpened_selectTheCurrentAccount() {
        val gate = CompletableDeferred<Unit>().also { accounts.gate = it }
        openDialog()

        gate.complete(Unit)

        composeRule.waitUntil(TIMEOUT) { dialogShows("Main") }
    }

    @Test
    fun dialog_showsTheNameAndPriceOfTheInvoiceInsteadOfItsNumber() {
        openDialog()

        composeRule.onNode(inDialog("Groceries")).assertIsDisplayed()
        composeRule.onNode(inDialog(money("12.00"))).assertIsDisplayed()
        composeRule.onNode(inDialog("31")).assertDoesNotExist()
    }

    @Test
    fun picker_isAFieldLabelledKontoWithTheCurrentAccount() {
        openDialog()

        composeRule.waitUntil(TIMEOUT) { composeRule.onAllNodes(accountField()).fetchSemanticsNodes().isNotEmpty() }
        composeRule.waitUntil(TIMEOUT) { fieldText() == "Main" }
        composeRule.onNode(accountField()).assertIsDisplayed()
    }

    @Test
    fun field_opensTheListWhereverItIsTappedAndShowsTheChosenAccount() {
        openDialog()
        composeRule.waitUntil(TIMEOUT) { dialogShows("Main") }

        listOf(0.05f, 0.95f).forEach { x ->
            composeRule.onNode(accountField()).performTouchInput { click(Offset(width * x, centerY)) }
            composeRule.waitForText("Savings")
            composeRule.onNode(hasText("Savings") and hasAnyAncestor(isPopup())).performClick()
            composeRule.waitForIdle()
            assertEquals("Savings", fieldText())
            composeRule.onNode(isPopup()).assertDoesNotExist()
        }
    }

    private fun accountField() =
        SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText) and hasText("Konto") and
            hasAnyAncestor(isDialog())

    private fun fieldText() =
        composeRule.onNode(accountField()).fetchSemanticsNode().config[SemanticsProperties.EditableText].text

    private fun account(id: Int, name: String) =
        Account(id, name, BigDecimal("100.00"), BigDecimal.ZERO, BigDecimal.ZERO)

    private fun hold(vararg held: Account) {
        AccountHolder.accounts = held.map { it.toSimpleAccount() }.toMutableList()
    }

    private fun openDialog() {
        val accountViewModel = AccountViewModel(AccountRepository(accounts))
        val invoiceViewModel = InvoiceViewModel(InvoiceRepository(invoices))
        composeRule.setContent {
            MaterialTheme {
                AccountOutcomeDetailsScreen(
                    accountId = ACCOUNT_ID,
                    name = "Main",
                    outcome = "12.00",
                    accountViewModel = accountViewModel,
                    invoiceViewModel = invoiceViewModel,
                    invoiceRemoved = "Removed",
                    failedToRemoveInvoice = "Remove failed",
                    failedToLoadAccountInvoices = "Invoices failed",
                    onOpenInvoiceDetails = { _, _, _ -> }
                )
            }
        }
        composeRule.waitForText("Groceries")
        composeRule.onNodeWithContentDescription(MORE).performClick()
        composeRule.onNodeWithText(context.getString(R.string.change_account)).performClick()
        composeRule.waitForDialog(context.getString(R.string.dialog_title_change_account_invoice))
    }

    private fun inDialog(name: String) = hasText(name) and hasAnyAncestor(isDialog())

    private fun dialogShows(name: String) =
        composeRule.onAllNodes(inDialog(name)).fetchSemanticsNodes().isNotEmpty()

    /** A real touch on the selected account, which is the picker. */
    private fun openList(selected: String) {
        composeRule.waitUntil(TIMEOUT) { dialogShows(selected) }
        composeRule.onNode(inDialog(selected)).performTouchInput { click(center) }
        composeRule.waitForIdle()
    }

    private fun choose(selected: String, target: String) {
        openList(selected)
        composeRule.waitForText(target)
        composeRule.onNodeWithText(target).performClick()
        composeRule.waitForIdle()
    }

    private fun confirm() {
        composeRule.onNodeWithText(context.getString(R.string.ok))
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
    }

    private fun assertMovedTo(account: Int) {
        composeRule.waitUntil(TIMEOUT) { invoices.moves.isNotEmpty() }
        assertEquals(listOf(UpdateInvoiceAccountRequest(31, ACCOUNT_ID, account)), invoices.moves.toList())
    }
}

/** The list of account operations. */
@RunWith(AndroidJUnit4::class)
class ClientFixesOperationsListTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val accounts = ClientFixesAccounts()
    private val openedInvoices = CopyOnWriteArrayList<Triple<Long, String?, String>>()
    private val defaultLocale = Locale.getDefault()

    @Before
    fun useAnotherLocale() {
        MonthSelector.month = 0
        Locale.setDefault(Locale.US)
    }

    @After
    fun restoreLocale() {
        Locale.setDefault(defaultLocale)
    }

    @Test
    fun operations_areGroupedByDayNewestFirstInServerOrder() {
        accounts.operations = listOf(
            outcome(1, "2026-12-27", "B first"),
            outcome(2, "2026-12-28", "A first"),
            income(3, "2026-12-27", "B second"),
            income(4, "2026-12-28", "A second"),
            outcome(5, "2026-11-30", "C")
        )
        openScreen()

        val expected = listOf(
            "28 grudnia 2026", "A first", "A second",
            "27 grudnia 2026", "B first", "B second",
            "30 listopada 2026", "C"
        )
        composeRule.waitForText("28 grudnia 2026")
        expected.forEach { assertEquals(it, 1, composeRule.onAllNodesWithText(it).fetchSemanticsNodes().size) }
        assertEquals(expected, expected.sortedBy { top(it) })
    }

    @Test
    fun dayHeaders_haveNoLeadingZeroAndPolishMonths() {
        accounts.operations = listOf(
            outcome(1, "2026-09-10", "Nine"),
            outcome(2, "2026-05-03", "Five"),
            outcome(3, "2026-01-01", "One")
        )
        openScreen()

        listOf("10 września 2026", "3 maja 2026", "1 stycznia 2026").forEach { composeRule.waitForText(it) }
    }

    @Test
    fun rows_haveNoDateAndNoArrow() {
        accounts.operations = listOf(
            outcome(1, "2026-12-28", "Biedronka"),
            income(2, "2026-12-28", "Wypłata")
        )
        openScreen()

        composeRule.waitForText("Biedronka")
        composeRule.onNodeWithText("2026-12-28").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("OUTCOME", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithContentDescription("INCOME", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun rows_showNameAndSignedAmount() {
        accounts.operations = listOf(
            outcome(1, "2026-12-28", "Biedronka", "12"),
            income(2, "2026-12-28", "Wypłata", "25.11")
        )
        openScreen()

        composeRule.waitForText("Biedronka")
        assertSameRow("Biedronka", "-12,00\u00A0zł")
        assertSameRow("Wypłata", "+25,11\u00A0zł")
    }

    @Test
    fun rowsWithoutName_showWhatTheyAre() {
        accounts.operations = listOf(
            outcome(1, "2026-12-28", null, "1"),
            income(2, "2026-12-27", null, "2"),
            outcome(3, "2026-12-26", "  ", "3"),
            income(4, "2026-12-25", "", "4")
        )
        openScreen()

        composeRule.waitForText("Wydatek")
        assertEquals(2, composeRule.onAllNodesWithText("Wydatek").fetchSemanticsNodes().size)
        assertEquals(2, composeRule.onAllNodesWithText("Przychód").fetchSemanticsNodes().size)
    }

    @Test
    fun tapOnOutcome_opensItsInvoice() {
        accounts.operations = listOf(
            income(31, "2026-12-28", "Wypłata"),
            outcome(31, "2026-12-28", "Biedronka")
        )
        openScreen()
        composeRule.waitForText("Biedronka")

        composeRule.onNodeWithText("Biedronka").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(Triple(31L, "Biedronka", "2026-12-28")), openedInvoices.toList())
    }

    @Test
    fun tapOnOutcome_passesTheNameAndDateOfThatRow() {
        accounts.operations = listOf(
            outcome(31, "2026-12-28", "Biedronka"),
            outcome(32, "2026-11-30", null, "2")
        )
        openScreen()
        composeRule.waitForText("Biedronka")

        composeRule.onNodeWithText("Wydatek").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(Triple(32L, null as String?, "2026-11-30")), openedInvoices.toList())
    }

    @Test
    fun incomeRow_isNotClickable() {
        accounts.operations = listOf(income(2, "2026-12-28", "Wypłata"))
        openScreen()
        composeRule.waitForText("Wypłata")

        composeRule.onNodeWithText("Wypłata").assert(hasClickAction().not())
    }

    @Test
    fun noOperations_saysSoOnlyOnceTheyAreLoaded() {
        val gate = CompletableDeferred<Unit>().also { accounts.operationsGate = it }
        accounts.operations = emptyList()
        openScreen()
        composeRule.onNodeWithText(NO_OPERATIONS).assertDoesNotExist()

        gate.complete(Unit)

        composeRule.waitForText(NO_OPERATIONS)
    }

    @Test
    fun failedLoad_doesNotSayThereAreNoOperations() {
        accounts.operationsFailure = true
        openScreen()

        composeRule.waitForText("Operations failed")
        composeRule.onNodeWithText(NO_OPERATIONS).assertDoesNotExist()
    }

    @Test
    fun operations_doNotComeWithTheEmptyMessage() {
        accounts.operations = listOf(outcome(1, "2026-12-28", null))
        openScreen()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(NO_OPERATIONS).assertDoesNotExist()
    }

    @Test
    fun loadError_staysWithRetryUntilALoadSucceeds() {
        accounts.operationsFailure = true
        accounts.operations = listOf(outcome(1, "2026-12-28", "Biedronka"))
        openScreen()
        composeRule.awaitLoadError("Operations failed")
        composeRule.onNodeWithText(NO_OPERATIONS).assertDoesNotExist()
        composeRule.onNodeWithText("Saldo").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Poprzedni").assertIsDisplayed()

        val gate = CompletableDeferred<Unit>().also { accounts.operationsGate = it }
        accounts.operationsFailure = false
        composeRule.retry { accounts.operationLoads }
        composeRule.assertNoLoadError("Operations failed")

        gate.complete(Unit)
        composeRule.waitForText("Biedronka")
        composeRule.assertNoLoadError("Operations failed")
    }

    private fun outcome(id: Long, date: String, name: String?, value: String = "1.00") =
        AccountOperation(id, date, BigDecimal(value), ACCOUNT_ID, "OUTCOME", name)

    private fun income(id: Long, date: String, name: String?, value: String = "1.00") =
        AccountOperation(id, date, BigDecimal(value), ACCOUNT_ID, "INCOME", name)

    private fun openScreen() {
        val viewModel = AccountViewModel(AccountRepository(accounts))
        composeRule.setContent {
            MaterialTheme {
                AccountDetailsScreen(
                    viewModel = viewModel,
                    accountId = ACCOUNT_ID,
                    accountName = "Main",
                    incomeSum = "0",
                    outcomeSum = "0",
                    failedIncomeTypeMessage = "Income types failed",
                    failedOperationsMessage = "Operations failed",
                    onOpenIncomeDetails = {},
                    onOpenOutcomeDetails = {},
                    onOpenOutcomeRegister = {},
                    onOpenInvoiceDetails = { id, shopName, date -> openedInvoices += Triple(id, shopName, date) },
                    logTag = "ClientFixesScreenTest",
                    onTransferMoney = { _, _ -> null },
                    onAddIncome = { _, _, _ -> null }
                )
            }
        }
        composeRule.waitUntil(TIMEOUT) { accounts.operationLoads > 0 }
    }

    private fun top(text: String) = composeRule.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    /** Vertical centres close to each other, however the row is built. */
    private fun assertSameRow(name: String, amount: String) {
        fun centre(text: String) =
            composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.center.y
        val limit = with(composeRule.density) { 32.dp.toPx() }
        assertTrue("$name and $amount", abs(centre(name) - centre(amount)) < limit)
    }

    private companion object {
        const val NO_OPERATIONS = "Brak operacji w tym miesiącu"
    }
}

private val MONTH_NAMES = listOf(
    "Styczeń", "Luty", "Marzec", "Kwiecień", "Maj", "Czerwiec",
    "Lipiec", "Sierpień", "Wrzesień", "Październik", "Listopad", "Grudzień"
)

private fun monthName(offset: Int): String {
    val date = LocalDate.now().withDayOfMonth(1).plusMonths(offset.toLong())
    return "${MONTH_NAMES[date.monthValue - 1]} ${date.year}"
}

/** The accounts list is always about the current month. */
@RunWith(AndroidJUnit4::class)
class ClientFixesAccountListMonthTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val accounts = ClientFixesAccounts()
    private val lifecycle = TestLifecycle()

    @Before
    fun prepare() {
        MonthSelector.month = 0
        accounts.accounts = listOf(Account(ACCOUNT_ID, "Main", BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ZERO))
    }

    @After
    fun resetGlobals() {
        MonthSelector.month = 0
        AccountHolder.accounts = mutableListOf()
    }

    @Test
    fun list_hasNoMonthSwitcher() {
        openScreen()

        composeRule.onNodeWithContentDescription("Poprzedni").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Następny").assertDoesNotExist()
        composeRule.onNodeWithText(monthName(0)).assertDoesNotExist()
    }

    @Test
    fun entryAfterAnotherMonth_loadsTheCurrentOneOnce() {
        MonthSelector.month = -3

        openScreen()

        assertEquals(listOf(0), accounts.loadMonths.toList())
        assertEquals(0, MonthSelector.month)
    }

    @Test
    fun resumeAfterAnotherMonth_loadsTheCurrentOneOnce() {
        openScreen()
        composeRule.runOnUiThread { lifecycle.move(Lifecycle.State.STARTED) }
        composeRule.waitForIdle()

        // As the account details do when another month is chosen there.
        MonthSelector.month = -2
        composeRule.runOnUiThread { lifecycle.move(Lifecycle.State.RESUMED) }
        composeRule.waitUntil(TIMEOUT) { accounts.loads == 2 }
        composeRule.waitForIdle()

        assertEquals(listOf(0, 0), accounts.loadMonths.toList())
        assertEquals(0, MonthSelector.month)
    }

    @Test
    fun noAccounts_isSaidOnlyOnceTheyAreLoaded() {
        val gate = CompletableDeferred<Unit>().also { accounts.gate = it }
        accounts.accounts = emptyList()
        showScreen()
        composeRule.onNodeWithText(NO_ACCOUNTS).assertDoesNotExist()

        gate.complete(Unit)

        composeRule.waitForText(NO_ACCOUNTS)
    }

    @Test
    fun failedLoad_doesNotSayThereAreNoAccounts() {
        accounts.failure = true
        showScreen()

        composeRule.waitForText("Coś poszło nie tak")
        composeRule.onNodeWithText(NO_ACCOUNTS).assertDoesNotExist()
    }

    @Test
    fun loadedAccounts_comeWithoutTheEmptyText() {
        openScreen()

        composeRule.onNodeWithText(NO_ACCOUNTS).assertDoesNotExist()
    }

    @Test
    fun loadError_staysWithRetryUntilALoadSucceeds() {
        accounts.failure = true
        showScreen()
        composeRule.awaitLoadError("Coś poszło nie tak")
        composeRule.onNodeWithText(NO_ACCOUNTS).assertDoesNotExist()

        val gate = CompletableDeferred<Unit>().also { accounts.gate = it }
        accounts.failure = false
        composeRule.retry { accounts.loads }
        composeRule.assertNoLoadError("Coś poszło nie tak")

        gate.complete(Unit)
        composeRule.waitForText("Main")
        composeRule.assertNoLoadError("Coś poszło nie tak")
    }

    private fun openScreen() {
        showScreen()
        composeRule.waitForText("Main")
        composeRule.waitForIdle()
    }

    private fun showScreen() {
        val viewModel = AccountViewModel(AccountRepository(accounts))
        composeRule.runOnUiThread { lifecycle.move(Lifecycle.State.RESUMED) }
        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycle) {
                MaterialTheme { AccountScreen(viewModel = viewModel, onOpenDetails = {}, onOpenEdit = { _, _ -> }) }
            }
        }
        composeRule.waitUntil(TIMEOUT) { accounts.loads > 0 }
        composeRule.waitForIdle()
    }
}

/** The month switcher of the account details. */
@RunWith(AndroidJUnit4::class)
class ClientFixesAccountDetailsMonthTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val accounts = ClientFixesAccounts()
    private val lifecycle = TestLifecycle()
    private val openedIncome = CopyOnWriteArrayList<String>()
    private val openedOutcome = CopyOnWriteArrayList<String>()

    @Before
    fun prepare() {
        MonthSelector.month = 0
        accounts.accountsOfMonth = { month -> accountsOf(month) }
    }

    @After
    fun resetGlobals() {
        MonthSelector.month = 0
    }

    @Test
    fun switcherIsAtTheTopWithoutAnAccountNameHeading() {
        openScreen()

        val name = composeRule.onNodeWithText(monthName(0)).assertIsDisplayed().fetchSemanticsNode()
        composeRule.onNodeWithContentDescription("Poprzedni").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Następny").assertIsNotEnabled()
        val balance = composeRule.onNodeWithText("Saldo", useUnmergedTree = true).assertIsDisplayed()
            .fetchSemanticsNode()
        assertTrue(name.boundsInRoot.bottom <= balance.boundsInRoot.top)
        composeRule.onNodeWithText("Main", substring = true).assertDoesNotExist()
    }

    @Test
    fun entry_loadsOperationsAndAccountsOnce() {
        openScreen()
        assertSums(0)

        assertLoads(0)
    }

    @Test
    fun eachMonthChange_reloadsBothOnceForThatMonth() {
        openScreen()
        assertSums(0)

        previous()
        assertMonthShown(-1)
        previous()
        assertMonthShown(-2)
        composeRule.onNodeWithContentDescription("Następny").assertIsEnabled().performClick()
        assertMonthShown(-1)
        composeRule.onNodeWithText(monthName(-1)).performClick()
        assertMonthShown(0)

        composeRule.onNodeWithContentDescription("Następny").assertIsNotEnabled()
        assertLoads(0, -1, -2, -1, 0)
    }

    @Test
    fun whileTheNewMonthLoads_sumsAreDashesAndAreWhatDetailsReceive() {
        openScreen()
        assertSums(0)
        val gate = CompletableDeferred<Unit>().also { accounts.gatesOfMonths[-1] = it }

        previous()
        composeRule.waitUntil(TIMEOUT) { accounts.loadMonths.size == 2 }

        assertDashes()
        assertBalanceShown()
        openBothDetails()
        assertEquals(listOf(DASH), openedIncome.toList())
        assertEquals(listOf(DASH), openedOutcome.toList())

        gate.complete(Unit)

        assertSums(-1)
        openBothDetails()
        assertEquals(listOf(DASH, money(income(-1))), openedIncome.toList())
        assertEquals(listOf(DASH, money(outcome(-1))), openedOutcome.toList())
    }

    @Test
    fun monthChangeBeforeTheFirstLoad_replacesThePlaceholdersWithDashes() {
        accounts.gatesOfMonths[0] = CompletableDeferred()
        accounts.gatesOfMonths[-1] = CompletableDeferred()
        openScreen()
        composeRule.onNodeWithText(INCOME_PLACEHOLDER).assertExists()

        previous()
        composeRule.waitUntil(TIMEOUT) { accounts.loadMonths.size == 2 }

        // The balance has not been loaded either.
        assertDashes(count = 3)
        composeRule.onNodeWithText(INCOME_PLACEHOLDER).assertDoesNotExist()
        composeRule.onNodeWithText(OUTCOME_PLACEHOLDER).assertDoesNotExist()
    }

    @Test
    fun failedLoadOfTheNewMonth_keepsDashes() {
        openScreen()
        assertSums(0)
        accounts.failingMonths += -1

        previous()
        composeRule.waitUntil(TIMEOUT) { accounts.loadMonths.size == 2 }
        settle()

        assertDashes()
        assertBalanceShown()
        openBothDetails()
        assertEquals(listOf(DASH), openedIncome.toList())
        assertEquals(listOf(DASH), openedOutcome.toList())
    }

    @Test
    fun newMonthWithoutTheAccount_keepsDashes() {
        accounts.accountsOfMonth = { month -> accountsOf(month).filter { month == 0 || it.id != ACCOUNT_ID } }
        openScreen()
        assertSums(0)

        previous()
        composeRule.waitUntil(TIMEOUT) { accounts.loadMonths.size == 2 }
        settle()

        assertDashes()
        assertBalanceShown()
    }

    @Test
    fun lateResultOfALeftMonth_isNotShown() {
        openScreen()
        assertSums(0)
        val late = CompletableDeferred<Unit>().also { accounts.gatesOfMonths[-1] = it }

        previous()
        composeRule.waitUntil(TIMEOUT) { accounts.loadMonths.size == 2 }
        previous()
        assertSums(-2)

        late.complete(Unit)
        settle()

        assertSums(-2)
        composeRule.onNodeWithText(money(income(-1))).assertDoesNotExist()
    }

    @Test
    fun resume_keepsTheChosenMonth() {
        openScreen()
        previous()
        assertMonthShown(-1)

        composeRule.pauseAndResume(lifecycle)
        composeRule.waitUntil(TIMEOUT) { accounts.loadMonths.size == 3 }

        assertMonthShown(-1)
        assertLoads(0, -1, -1)
    }

    @Test
    fun failedResume_keepsTheSumsOfTheChosenMonth() {
        openScreen()
        previous()
        assertSums(-1)

        accounts.failingMonths += -1
        composeRule.pauseAndResume(lifecycle)
        composeRule.waitUntil(TIMEOUT) { accounts.loadMonths.size == 3 }
        settle()

        assertSums(-1)
    }

    @Test
    fun recreation_keepsTheChosenMonth() {
        val restorationTester = StateRestorationTester(composeRule)
        composeRule.runOnUiThread { lifecycle.move(Lifecycle.State.RESUMED) }
        restorationTester.setContent(screen())
        previous()
        previous()
        assertMonthShown(-2)
        val loads = accounts.loadMonths.size
        val operationLoads = accounts.operationLoads

        // A new process starts with the current month.
        MonthSelector.month = 0
        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitUntil(TIMEOUT) {
            accounts.loadMonths.size > loads && accounts.operationLoads > operationLoads
        }

        assertMonthShown(-2)
        assertEquals(-2, accounts.loadMonths.last())
        assertEquals(-2, accounts.operationMonths.last())
    }

    private fun screen(): @Composable () -> Unit {
        val viewModel = AccountViewModel(AccountRepository(accounts))
        return {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycle) {
                MaterialTheme {
                    AccountDetailsScreen(
                        viewModel = viewModel,
                        accountId = ACCOUNT_ID,
                        accountName = "Main",
                        incomeSum = INCOME_PLACEHOLDER,
                        outcomeSum = OUTCOME_PLACEHOLDER,
                        failedIncomeTypeMessage = "Income types failed",
                        failedOperationsMessage = "Operations failed",
                        onOpenIncomeDetails = { openedIncome += it },
                        onOpenOutcomeDetails = { openedOutcome += it },
                        onOpenOutcomeRegister = {},
                        onOpenInvoiceDetails = { _, _, _ -> },
                        logTag = "ClientFixesScreenTest",
                        onTransferMoney = { _, _ -> null },
                        onAddIncome = { _, _, _ -> null }
                    )
                }
            }
        }
    }

    private fun openScreen() {
        composeRule.runOnUiThread { lifecycle.move(Lifecycle.State.RESUMED) }
        composeRule.setContent(screen())
        composeRule.waitUntil(TIMEOUT) { accounts.operationLoads > 0 && accounts.loads > 0 }
        composeRule.waitForIdle()
    }

    private fun previous() {
        composeRule.onNodeWithContentDescription("Poprzedni").performClick()
        composeRule.waitForIdle()
    }

    private fun settle() {
        composeRule.waitForIdle()
        Thread.sleep(300)
        composeRule.waitForIdle()
    }

    private fun assertMonthShown(month: Int) {
        composeRule.onNodeWithText(monthName(month)).assertIsDisplayed()
        assertSums(month)
        assertEquals(month, MonthSelector.month)
    }

    private fun assertSums(month: Int) {
        composeRule.waitForText(money(income(month)))
        composeRule.waitForText(money(outcome(month)))
    }

    private fun assertBalanceShown() {
        composeRule.onNodeWithText(money("100.00"), useUnmergedTree = true).assertIsDisplayed()
    }

    private fun assertDashes(count: Int = 2) {
        composeRule.waitForIdle()
        assertEquals(count, composeRule.onAllNodesWithText(DASH, useUnmergedTree = true).fetchSemanticsNodes().size)
        composeRule.onNodeWithText(money(income(0))).assertDoesNotExist()
        composeRule.onNodeWithText(money(outcome(0))).assertDoesNotExist()
    }

    private fun openBothDetails() {
        composeRule.onNodeWithText(context.getString(R.string.income)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.outcome)).performClick()
        composeRule.waitForIdle()
    }

    private fun assertLoads(vararg months: Int) {
        composeRule.waitForIdle()
        assertEquals(months.toList(), accounts.loadMonths.toList())
        assertEquals(months.toList(), accounts.operationMonths.toList())
    }

    private val context: Context = ApplicationProvider.getApplicationContext()

    /** Different for each month, so values of another month are visible. */
    private fun income(month: Int) = "${1000 - month}.00"

    private fun outcome(month: Int) = "${500 - month}.00"

    private fun accountsOf(month: Int) = listOf(
        Account(7, "Savings", BigDecimal("500.00"), BigDecimal("777.00"), BigDecimal("888.00")),
        Account(ACCOUNT_ID, "Main", BigDecimal("100.00"), BigDecimal(outcome(month)), BigDecimal(income(month)))
    )

    private companion object {
        const val DASH = "—"
        const val INCOME_PLACEHOLDER = "income placeholder"
        const val OUTCOME_PLACEHOLDER = "outcome placeholder"
    }
}

/** The date and amount fields of the income and transfer dialogs. */
@RunWith(AndroidJUnit4::class)
class ClientFixesDialogFieldsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val accounts = ClientFixesAccounts()
    private val today = LocalDate.now()
    private val other = today.minusDays(40)
    private val addedDates = CopyOnWriteArrayList<LocalDate>()

    @Before
    fun prepare() {
        MonthSelector.month = 0
        AccountHolder.accounts = mutableListOf()
        accounts.accounts = listOf(
            Account(ACCOUNT_ID, "Main", BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ZERO),
            Account(7, "Savings", BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ZERO)
        )
    }

    @After
    fun resetGlobals() {
        AccountHolder.accounts = mutableListOf()
    }

    @Test
    fun incomeDate_isAPolishFieldWithoutACalendar() {
        openIncomeDialog()

        composeRule.dateField().assertIsDisplayed().assert(hasText(polishDate(today)))
        composeRule.assertNoDatePicker()
    }

    @Test
    fun confirmedIncomeDate_isShownAndSent() {
        openIncomeDialog()

        composeRule.pickDate(other, context.getString(R.string.ok))

        composeRule.dateField().assert(hasText(polishDate(other)))
        enterAmountAndConfirm()
        composeRule.waitUntil(TIMEOUT) { accounts.addedIncome.size == 1 }
        assertEquals(listOf(other), addedDates.toList())
        assertEquals(other.toString(), accounts.addedIncome.single().date)
    }

    @Test
    fun cancelledIncomeDate_keepsTheOldOne() {
        openIncomeDialog()
        composeRule.pickDate(other, context.getString(R.string.ok))

        composeRule.pickDate(today.minusDays(3), context.getString(R.string.cancel))

        composeRule.dateField().assert(hasText(polishDate(other)))
        enterAmountAndConfirm()
        composeRule.waitUntil(TIMEOUT) { accounts.addedIncome.size == 1 }
        assertEquals(listOf(other), addedDates.toList())
    }

    @Test
    fun incomeDialog_stillNamesTheAccount() {
        openIncomeDialog()

        composeRule.onNode(hasText("Main") and hasAnyAncestor(isDialog())).assertIsDisplayed()
        assertEquals(1, composeRule.onAllNodesWithText("Main").fetchSemanticsNodes().size)
    }

    @Test
    fun incomeAmount_startsEmptyWithACurrencySuffix() {
        openIncomeDialog()

        assertEmptyAmountWithSuffix()
    }

    @Test
    fun emptyIncomeAmount_isRejected() {
        openIncomeDialog()

        confirm()

        composeRule.waitForText(context.getString(R.string.error_invalid_price_or_amount))
        assertEquals(0, accounts.addedIncome.size)
    }

    @Test
    fun transferAmount_startsEmptyWithACurrencySuffix() {
        openTransferDialog()

        assertEmptyAmountWithSuffix()
    }

    @Test
    fun emptyTransferAmount_isRejected() {
        openTransferDialog()

        confirm()

        composeRule.waitForText(context.getString(R.string.error_invalid_price_or_amount))
        assertEquals(0, accounts.transfers.size)
    }

    private fun amountField() =
        composeRule.onNode(hasSetTextAction() and hasText(context.getString(R.string.label_value)))

    private fun assertEmptyAmountWithSuffix() {
        val field = amountField().fetchSemanticsNode()
        assertEquals("", field.config[SemanticsProperties.EditableText].text)
        val suffix = composeRule.onNode(hasText("zł") and hasAnyAncestor(isDialog()), useUnmergedTree = true)
            .assertIsDisplayed().fetchSemanticsNode()
        assertTrue(field.boundsInRoot.contains(suffix.boundsInRoot.center))
    }

    private fun confirm() {
        composeRule.onNodeWithText(context.getString(R.string.ok))
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
    }

    private fun enterAmountAndConfirm() {
        amountField().performTextReplacement("50")
        confirm()
    }

    private fun openIncomeDialog() {
        open()
        composeRule.chooseAction(context.getString(R.string.add_income))
        composeRule.waitForText("Salary")
    }

    private fun openTransferDialog() {
        open()
        composeRule.chooseAction(context.getString(R.string.transfer_money))
        composeRule.waitForDialog(context.getString(R.string.dialog_title_transfer_money))
    }

    private fun open() {
        val viewModel = AccountViewModel(AccountRepository(accounts))
        composeRule.setContent {
            MaterialTheme {
                AccountDetailsScreen(
                    viewModel = viewModel,
                    accountId = ACCOUNT_ID,
                    accountName = "Main",
                    incomeSum = "0",
                    outcomeSum = "0",
                    failedIncomeTypeMessage = "Income types failed",
                    failedOperationsMessage = "Operations failed",
                    onOpenIncomeDetails = {},
                    onOpenOutcomeDetails = {},
                    onOpenOutcomeRegister = {},
                    onOpenInvoiceDetails = { _, _, _ -> },
                    logTag = "ClientFixesScreenTest",
                    onTransferMoney = { value, target ->
                        viewModel.transferMoney(TransferMoneyRequest(ACCOUNT_ID, value, target))
                    },
                    onAddIncome = { value, date, description ->
                        addedDates += date
                        viewModel.addIncome(AccountIncomeRequest(ACCOUNT_ID, value, date.toString(), description))
                    }
                )
            }
        }
        composeRule.waitUntil(TIMEOUT) { accounts.operationLoads > 0 && accounts.loads > 0 }
        composeRule.waitForIdle()
    }
}

/** The entries of one day follow its header; the days go from the newest one. */
private fun ComposeContentTestRule.assertFromTop(vararg texts: String) {
    val tops = texts.map {
        assertEquals(it, 1, onAllNodesWithText(it).fetchSemanticsNodes().size)
        onNodeWithText(it, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top
    }
    assertEquals("${texts.toList()} at $tops", tops.sorted(), tops)
}

/** Name and amount are separate texts at the same height. */
private fun ComposeContentTestRule.assertRow(name: String, amount: String) {
    fun centre(text: String) = onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.center.y
    val limit = with(density) { 24.dp.toPx() }
    assertTrue("$name and $amount", abs(centre(name) - centre(amount)) < limit)
}

/** The income list of an account, on a fake API helper. */
@RunWith(AndroidJUnit4::class)
class ClientFixesIncomeListTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val accounts = ClientFixesAccounts()
    private val defaultLocale = Locale.getDefault()

    @Before
    fun useAnotherLocale() {
        Locale.setDefault(Locale.US)
        accounts.incomes = listOf(
            income(1, "2026-11-30", "Refund", "5.50"),
            income(2, "2026-12-28", "Salary", "1000.00"),
            income(3, "2026-12-28", "Bonus", "200.25")
        )
    }

    @After
    fun restoreLocale() {
        Locale.setDefault(defaultLocale)
    }

    @Test
    fun sumStaysAtTheTopWithoutAnAccountNameHeading() {
        openScreen()

        composeRule.assertFromTop(context.getString(R.string.income), "sum of incomes", "28 grudnia 2026")
        composeRule.onNodeWithText("Main").assertDoesNotExist()
    }

    @Test
    fun incomes_areGroupedByDayNewestFirst() {
        openScreen()

        composeRule.assertFromTop("28 grudnia 2026", "Salary", "Bonus", "30 listopada 2026", "Refund")
    }

    @Test
    fun rows_showNameAndUnsignedAmountWithoutADate() {
        openScreen()

        composeRule.assertRow("Salary", money("1000.00"))
        composeRule.assertRow("Bonus", money("200.25"))
        composeRule.assertRow("Refund", money("5.50"))
        composeRule.onNodeWithText("2026-12-28", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("2026-11-30", substring = true).assertDoesNotExist()
    }

    @Test
    fun noIncomes_isSaidOnlyOnceTheyAreLoaded() {
        val gate = CompletableDeferred<Unit>().also { accounts.incomesGate = it }
        accounts.incomes = emptyList()
        showScreen()
        composeRule.onNodeWithText(NO_INCOMES).assertDoesNotExist()

        gate.complete(Unit)

        composeRule.waitForText(NO_INCOMES)
    }

    @Test
    fun failedLoad_doesNotSayThereAreNoIncomes() {
        accounts.incomesFailure = true
        showScreen()

        composeRule.waitForText("Incomes failed")
        composeRule.onNodeWithText(NO_INCOMES).assertDoesNotExist()
    }

    @Test
    fun loadedIncomes_comeWithoutTheEmptyText() {
        openScreen()

        composeRule.onNodeWithText(NO_INCOMES).assertDoesNotExist()
    }

    @Test
    fun loadError_staysWithRetryUntilALoadSucceeds() {
        accounts.incomesFailure = true
        showScreen()
        composeRule.awaitLoadError("Incomes failed")
        composeRule.onNodeWithText(NO_INCOMES).assertDoesNotExist()
        composeRule.onNodeWithText("sum of incomes").assertIsDisplayed()

        val gate = CompletableDeferred<Unit>().also { accounts.incomesGate = it }
        accounts.incomesFailure = false
        composeRule.retry { accounts.incomeLoads }
        composeRule.assertNoLoadError("Incomes failed")

        gate.complete(Unit)
        composeRule.waitForText("Salary")
        composeRule.assertNoLoadError("Incomes failed")
    }

    private fun income(id: Long, date: String, description: String, value: String) =
        AccountIncome(id, "Main", BigDecimal(value), date, description)

    private fun openScreen() {
        showScreen()
        composeRule.waitForText("Salary")
    }

    private fun showScreen() {
        val viewModel = AccountViewModel(AccountRepository(accounts))
        composeRule.setContent {
            MaterialTheme {
                AccountIncomeDetailsScreen(
                    viewModel = viewModel,
                    accountId = ACCOUNT_ID,
                    name = "Main",
                    incomeSum = "sum of incomes",
                    failedMessage = "Incomes failed"
                )
            }
        }
        composeRule.waitUntil(TIMEOUT) { accounts.incomeLoads > 0 }
        composeRule.waitForIdle()
    }
}

/** The expense list of an account, on fake API helpers. */
@RunWith(AndroidJUnit4::class)
class ClientFixesOutcomeListTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val accounts = ClientFixesAccounts()
    private val invoices = ClientFixesInvoices()
    private val opened = CopyOnWriteArrayList<Triple<Long, String?, String>>()
    private val defaultLocale = Locale.getDefault()

    @Before
    fun useAnotherLocale() {
        Locale.setDefault(Locale.US)
        AccountHolder.accounts = mutableListOf()
        accounts.accounts = listOf(Account(ACCOUNT_ID, "Main", BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ZERO))
    }

    @After
    fun restoreGlobals() {
        Locale.setDefault(defaultLocale)
        AccountHolder.accounts = mutableListOf()
    }

    @Test
    fun sumStaysAtTheTopWithoutAnAccountNameHeading() {
        openScreen(invoice(1, "2026-12-28", "Groceries"))

        composeRule.assertFromTop(context.getString(R.string.outcome), "sum of expenses", "28 grudnia 2026")
        composeRule.onNodeWithText("Main").assertDoesNotExist()
    }

    @Test
    fun expenses_areGroupedByDayNewestFirst() {
        openScreen(
            invoice(1, "2026-11-30", "Fuel"),
            invoice(2, "2026-12-28", "Groceries"),
            invoice(3, "2026-12-28", "Pharmacy")
        )

        composeRule.assertFromTop("28 grudnia 2026", "Groceries", "Pharmacy", "30 listopada 2026", "Fuel")
    }

    @Test
    fun rows_showNameAndUnsignedAmountWithoutADate() {
        openScreen(invoice(1, "2026-12-28", "Groceries", "12.30"))

        composeRule.assertRow("Groceries", money("12.30"))
        composeRule.onNodeWithText("2026-12-28", substring = true).assertDoesNotExist()
    }

    @Test
    fun rows_offerTheirActionsOnlyInTheMenu() {
        openScreen(invoice(1, "2026-12-28", "Groceries"))

        composeRule.onNodeWithContentDescription(context.getString(R.string.content_desc_delete_invoice))
            .assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.change_account)).assertDoesNotExist()
        composeRule.onNodeWithText(DELETE).assertDoesNotExist()

        composeRule.onNodeWithContentDescription(MORE).assertHasClickAction().performClick()

        listOf(DELETE, context.getString(R.string.change_account)).forEach {
            composeRule.onNode(hasText(it) and hasAnyAncestor(isPopup())).assertIsDisplayed()
        }
        assertEquals(emptyList<Triple<Long, String?, String>>(), opened.toList())
    }

    @Test
    fun deleteAction_removesTheChosenExpenseOnceConfirmed() {
        openScreen(invoice(1, "2026-12-28", "Groceries"), invoice(2, "2026-12-28", "Pharmacy"))

        chooseForSecondRow(DELETE)

        composeRule.onNode(isPopup()).assertDoesNotExist()
        composeRule.waitForDialog(context.getString(R.string.dialog_title_invoice_removal))
        assertEquals(emptyList<Long>(), invoices.deleted.toList())
        composeRule.onNodeWithText(context.getString(R.string.ok)).performClick()
        composeRule.waitUntil(TIMEOUT) {
            composeRule.onAllNodesWithText("Pharmacy").fetchSemanticsNodes().isEmpty()
        }
        assertEquals(listOf(2L), invoices.deleted.toList())
        composeRule.onNodeWithText("Groceries").assertExists()
    }

    @Test
    fun cancelledDelete_sendsNothing() {
        openScreen(invoice(1, "2026-12-28", "Groceries"), invoice(2, "2026-12-28", "Pharmacy"))
        chooseForSecondRow(DELETE)

        composeRule.onNodeWithText(context.getString(R.string.cancel)).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Pharmacy").assertExists()
        assertEquals(emptyList<Long>(), invoices.deleted.toList())
    }

    @Test
    fun changeAccountAction_opensItsDialogForThatExpense() {
        openScreen(invoice(1, "2026-12-28", "Groceries"), invoice(2, "2026-12-28", "Pharmacy", "7.00"))

        chooseForSecondRow(context.getString(R.string.change_account))

        composeRule.onNode(isPopup()).assertDoesNotExist()
        composeRule.waitForDialog(context.getString(R.string.dialog_title_change_account_invoice))
        composeRule.onNode(hasText("Pharmacy") and hasAnyAncestor(isDialog())).assertExists()
        composeRule.onNode(hasText(money("7.00")) and hasAnyAncestor(isDialog())).assertExists()
    }

    @Test
    fun tap_opensTheReceipt() {
        openScreen(invoice(31, "2026-12-28", "Groceries"))

        composeRule.onNodeWithText("Groceries").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(Triple(31L, "Groceries", "2026-12-28")), opened.toList())
    }

    @Test
    fun tap_passesTheNameAndDateOfThatRow() {
        openScreen(invoice(31, "2026-12-28", "Groceries"), invoice(32, "2026-11-30", "Fuel"))

        composeRule.onNodeWithText("Fuel").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(Triple(32L, "Fuel", "2026-11-30")), opened.toList())
    }

    @Test
    fun longPress_opensTheAccountChange() {
        openScreen(invoice(31, "2026-12-28", "Groceries"))

        composeRule.onNodeWithText("Groceries").performTouchInput { longClick() }

        composeRule.waitForDialog(context.getString(R.string.dialog_title_change_account_invoice))
        assertEquals(emptyList<Triple<Long, String?, String>>(), opened.toList())
    }

    @Test
    fun noExpenses_isSaidOnlyOnceTheyAreLoaded() {
        val gate = CompletableDeferred<Unit>().also { accounts.invoicesGate = it }
        accounts.invoices = emptyList()
        showScreen()
        composeRule.onNodeWithText(NO_EXPENSES).assertDoesNotExist()

        gate.complete(Unit)

        composeRule.waitForText(NO_EXPENSES)
    }

    @Test
    fun failedLoad_doesNotSayThereAreNoExpenses() {
        accounts.invoicesFailure = true
        showScreen()

        composeRule.waitForText("Invoices failed")
        composeRule.onNodeWithText(NO_EXPENSES).assertDoesNotExist()
    }

    @Test
    fun loadedExpenses_comeWithoutTheEmptyText() {
        openScreen(invoice(1, "2026-12-28", "Groceries"))

        composeRule.onNodeWithText(NO_EXPENSES).assertDoesNotExist()
    }

    @Test
    fun loadError_staysWithRetryUntilALoadSucceeds() {
        accounts.invoicesFailure = true
        accounts.invoices = listOf(invoice(1, "2026-12-28", "Groceries"))
        showScreen()
        composeRule.awaitLoadError("Invoices failed")
        composeRule.onNodeWithText(NO_EXPENSES).assertDoesNotExist()
        composeRule.onNodeWithText("sum of expenses").assertIsDisplayed()

        val gate = CompletableDeferred<Unit>().also { accounts.invoicesGate = it }
        accounts.invoicesFailure = false
        composeRule.retry { accounts.invoiceLoads }
        composeRule.assertNoLoadError("Invoices failed")

        gate.complete(Unit)
        composeRule.waitForText("Groceries")
        composeRule.assertNoLoadError("Invoices failed")
    }

    private fun chooseForSecondRow(action: String) {
        composeRule.onAllNodesWithContentDescription(MORE)[1].performClick()
        composeRule.onNodeWithText(action).performClick()
        composeRule.waitForIdle()
    }

    private fun invoice(id: Long, date: String, name: String, price: String = "1.00") =
        AccountInvoice(id, name, date, BigDecimal(price), "Main")

    private fun openScreen(vararg items: AccountInvoice) {
        accounts.invoices = items.toList()
        showScreen()
        composeRule.waitForText(items.first().name)
        composeRule.waitForIdle()
    }

    private fun showScreen() {
        val accountViewModel = AccountViewModel(AccountRepository(accounts))
        val invoiceViewModel = InvoiceViewModel(InvoiceRepository(invoices))
        composeRule.setContent {
            MaterialTheme {
                AccountOutcomeDetailsScreen(
                    accountId = ACCOUNT_ID,
                    name = "Main",
                    outcome = "sum of expenses",
                    accountViewModel = accountViewModel,
                    invoiceViewModel = invoiceViewModel,
                    invoiceRemoved = "Removed",
                    failedToRemoveInvoice = "Remove failed",
                    failedToLoadAccountInvoices = "Invoices failed",
                    onOpenInvoiceDetails = { id, shopName, date -> opened += Triple(id, shopName, date) }
                )
            }
        }
        composeRule.waitUntil(TIMEOUT) { accounts.invoiceLoads > 0 }
        composeRule.waitForIdle()
    }

    private companion object {
        const val DELETE = "Usuń"
    }
}

/** The items of one receipt, on a fake API helper. */
@RunWith(AndroidJUnit4::class)
class ClientFixesReceiptDetailsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val invoices = ClientFixesInvoices()
    private val defaultLocale = Locale.getDefault()

    @Before
    fun useAnotherLocale() {
        Locale.setDefault(Locale.US)
        invoices.details = listOf(
            item(1, "Bread", quantity = "2", price = "10.00", discount = "0.00", total = "20.00"),
            item(2, "Cheese", quantity = "0.5", price = "40.00", discount = "1.50", total = "18.50")
        )
    }

    @After
    fun restoreLocale() {
        Locale.setDefault(defaultLocale)
    }

    @Test
    fun header_showsShopDateAndTotalAboveTheItems() {
        openScreen()

        composeRule.assertFromTop("Corner shop", "28 grudnia 2026", money("38.50"), "Bread", "Cheese")
        composeRule.assertRow("Razem", money("38.50"))
        composeRule.onNodeWithText("2026-12-28", substring = true).assertDoesNotExist()
        assertEquals(listOf(31L), invoices.detailsAsked.toList())
    }

    @Test
    fun content_hasNoTitle() {
        openScreen()

        composeRule.onNodeWithText("Szczegóły paragonu").assertDoesNotExist()
    }

    @Test
    fun items_showNameTotalAndQuantityTimesPrice() {
        openScreen()

        composeRule.assertRow("Bread", money("20.00"))
        composeRule.assertRow("Cheese", money("18.50"))
        composeRule.assertFromTop(
            "Bread",
            "${formatQuantity(BigDecimal("2"))} × ${money("10.00")}",
            "Cheese",
            "${formatQuantity(BigDecimal("0.5"))} × ${money("40.00")}"
        )
        composeRule.onNodeWithText("Suma:", substring = true, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun discount_isShownOnlyWhenThereIsOne() {
        openScreen()

        composeRule.onNodeWithText("Rabat: ${money("1.50")}", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(
            1,
            composeRule.onAllNodesWithText("Rabat", substring = true, useUnmergedTree = true)
                .fetchSemanticsNodes().size
        )
    }

    @Test
    fun withoutShopAndDate_theTotalIsStillShown() {
        openScreen(shopName = null, date = null)

        composeRule.onNodeWithText("Razem", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText(money("38.50"), useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun total_appearsOnlyOnceTheItemsAreLoaded() {
        val gate = CompletableDeferred<Unit>().also { invoices.detailsGate = it }
        openScreen(waitFor = null)
        composeRule.onNodeWithText("Razem", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText(money("0"), useUnmergedTree = true).assertDoesNotExist()

        gate.complete(Unit)

        composeRule.waitForText(money("38.50"))
    }

    @Test
    fun emptyReceipt_hasNoTotal() {
        invoices.details = emptyList()
        openScreen(waitFor = "Brak pozycji")

        composeRule.onNodeWithText("Razem", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText(money("0"), useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun failedLoad_hasNoTotal() {
        invoices.detailsFailure = true
        openScreen(waitFor = "Details failed")

        composeRule.onNodeWithText("Razem", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText(money("0"), useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun loadError_staysWithRetryUntilALoadSucceeds() {
        invoices.detailsFailure = true
        openScreen(waitFor = null)
        composeRule.awaitLoadError("Details failed")
        composeRule.onNodeWithText("Brak pozycji").assertDoesNotExist()
        composeRule.onNodeWithText("Corner shop").assertIsDisplayed()

        val gate = CompletableDeferred<Unit>().also { invoices.detailsGate = it }
        invoices.detailsFailure = false
        composeRule.retry { invoices.detailsAsked.size }
        composeRule.assertNoLoadError("Details failed")

        gate.complete(Unit)
        composeRule.waitForText("Bread")
        composeRule.assertNoLoadError("Details failed")
    }

    private fun item(id: Int, name: String, quantity: String, price: String, discount: String, total: String) =
        InvoiceDetails(id, name, BigDecimal(quantity), BigDecimal(price), BigDecimal(discount), BigDecimal(total))

    private fun openScreen(
        shopName: String? = "Corner shop",
        date: String? = "2026-12-28",
        waitFor: String? = "Bread"
    ) {
        val viewModel = InvoiceViewModel(InvoiceRepository(invoices))
        composeRule.setContent {
            MaterialTheme {
                InvoiceDetailsScreen(
                    invoiceId = 31,
                    viewModel = viewModel,
                    errorMessage = "Details failed",
                    shopName = shopName,
                    date = date
                )
            }
        }
        composeRule.waitUntil(TIMEOUT) { invoices.detailsAsked.isNotEmpty() }
        waitFor?.let { composeRule.waitForText(it) }
        composeRule.waitForIdle()
    }
}

/** Runs the budget screen on a fake API helper, so no server is contacted. */
@RunWith(AndroidJUnit4::class)
class ClientFixesBudgetScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val budgets = ClientFixesBudgets()

    @Before
    fun resetMonth() {
        MonthSelector.month = 0
    }

    @After
    fun restoreMonth() {
        MonthSelector.month = 0
    }

    @Test
    fun recalculate_showsDataFromItsResponse() {
        openScreen()

        recalculate()

        composeRule.waitForText(RECALCULATED)
        composeRule.onNodeWithText(money("2000.00")).assertExists()
        composeRule.onNodeWithText(LOADED_NOW).assertDoesNotExist()
        assertEquals(1, budgets.recalculations)
    }

    @Test
    fun recalculate_doesNotLoadBudgetsAgain() {
        openScreen()
        val loads = budgets.loads

        recalculate()
        composeRule.waitUntil(TIMEOUT) { budgets.recalculations == 1 }
        composeRule.waitForIdle()

        assertEquals(loads, budgets.loads)
    }

    @Test
    fun recreationAfterRecalculation_doesNotSendItAgain() {
        val restoration = openRestorableScreen()
        recalculate()
        composeRule.waitUntil(TIMEOUT) { budgets.recalculations == 1 }
        composeRule.waitForIdle()

        restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        assertEquals(1, budgets.recalculations)
    }

    @Test
    fun recreationWhileRecalculating_doesNotSendItAgain() {
        val gate = CompletableDeferred<Unit>().also { budgets.gate = it }
        val restoration = openRestorableScreen()
        recalculate()
        composeRule.waitUntil(TIMEOUT) { budgets.recalculations == 1 }

        restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        val sent = budgets.recalculations
        gate.complete(Unit)

        assertEquals(1, sent)
    }

    @Test
    fun secondPressWhileRecalculating_sendsNothing() {
        val gate = CompletableDeferred<Unit>().also { budgets.gate = it }
        openScreen()
        recalculate()
        composeRule.waitUntil(TIMEOUT) { budgets.recalculations == 1 }

        recalculate()
        composeRule.waitForIdle()
        val sent = budgets.recalculations
        gate.complete(Unit)

        assertEquals(1, sent)
    }

    @Test
    fun pressAfterRecalculationFinished_sendsAgain() {
        openScreen()
        recalculate()
        composeRule.waitUntil(TIMEOUT) { budgets.recalculations == 1 }
        composeRule.waitForIdle()

        recalculate()

        composeRule.waitUntil(TIMEOUT) { budgets.recalculations == 2 }
    }

    @Test
    fun monthSwitchWhileRecalculating_ignoresTheLateResult() {
        val gate = CompletableDeferred<Unit>().also { budgets.gate = it }
        openScreen()
        recalculate()
        composeRule.waitUntil(TIMEOUT) { budgets.recalculations == 1 }

        previousMonth()
        composeRule.waitForText(LOADED_PREVIOUS)
        gate.complete(Unit)
        composeRule.waitForIdle()

        composeRule.waitForText(LOADED_PREVIOUS)
        composeRule.onNodeWithText(money("1100.00")).assertExists()
        composeRule.onNodeWithText(RECALCULATED).assertDoesNotExist()
    }

    @Test
    fun monthSwitchAfterRecalculation_showsTheNewMonth() {
        openScreen()
        recalculate()
        composeRule.waitUntil(TIMEOUT) { budgets.recalculations == 1 }
        composeRule.waitForIdle()

        previousMonth()

        composeRule.waitForText(LOADED_PREVIOUS)
        composeRule.onNodeWithText(RECALCULATED).assertDoesNotExist()
    }

    @Test
    fun recalculationError_showsMessageAndKeepsData() {
        openScreen()
        budgets.failure = true

        recalculate()

        composeRule.waitForText("Nie udało się przeliczyć budżetu")
        composeRule.onNodeWithText(LOADED_NOW).assertExists()
        composeRule.onNodeWithText(money("1000.00")).assertExists()
    }

    private fun screen(): @Composable () -> Unit {
        val viewModel = BudgetViewModel(BudgetRepository(budgets))
        return { MaterialTheme { BudgetScreen(viewModel = viewModel, onOpenUpdateBudget = { _, _ -> }) } }
    }

    private fun openScreen() {
        composeRule.setContent(screen())
        composeRule.waitForText(LOADED_NOW)
    }

    private fun openRestorableScreen(): StateRestorationTester {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent(screen())
        composeRule.waitForText(LOADED_NOW)
        return restoration
    }

    private fun recalculate() {
        composeRule.onNodeWithText(context.getString(R.string.recalculate)).performClick()
    }

    private fun previousMonth() {
        composeRule.onNodeWithContentDescription("Poprzedni").performClick()
    }
}

private const val LOADED_NOW = "Loaded now"
private const val LOADED_PREVIOUS = "Loaded previous"
private const val RECALCULATED = "Recalculated"

private fun money(value: String): String = formatMoney(BigDecimal(value))

private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.waitForText(value: String) {
    waitUntil(TIMEOUT) { onAllNodesWithText(value).fetchSemanticsNodes().isNotEmpty() }
}

private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.waitForDialog(title: String) {
    waitUntil(TIMEOUT) { onAllNodes(hasText(title) and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty() }
}

private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.pauseAndResume(lifecycle: TestLifecycle) {
    runOnUiThread { lifecycle.move(Lifecycle.State.STARTED) }
    waitForIdle()
    runOnUiThread { lifecycle.move(Lifecycle.State.RESUMED) }
    waitForIdle()
}

private class TestLifecycle : LifecycleOwner {
    private val registry = LifecycleRegistry(this)

    override val lifecycle: Lifecycle get() = registry

    /** Main thread only. */
    fun move(state: Lifecycle.State) {
        registry.currentState = state
    }
}

/** Records launches instead of starting activities; the test dispatches the results. */
private class RecordingResultRegistry : ActivityResultRegistry(), ActivityResultRegistryOwner {
    val launched = CopyOnWriteArrayList<Int>()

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

private fun <T> serverError(): Response<T> =
    Response.error(500, ResponseBody.create(null, """{"code":"INTERNAL_ERROR","message":"Database is down"}"""))

private class ClientFixesAccounts : AccountApiHelper {
    @Volatile var loads = 0
    @Volatile var operationLoads = 0
    @Volatile var failure = false
    @Volatile var accounts = emptyList<Account>()

    /** Replaces the accounts once an income is added. */
    @Volatile var accountsAfterIncome: List<Account>? = null

    /** Holds the loads of accounts until completed. */
    @Volatile var gate: CompletableDeferred<Unit>? = null
    val addedIncome = CopyOnWriteArrayList<AccountIncomeRequest>()

    /** The selected month is read when a request is made, as the real helper does. */
    val loadMonths = CopyOnWriteArrayList<Int>()
    val operationMonths = CopyOnWriteArrayList<Int>()

    /** Replaces the accounts, per month offset. */
    @Volatile var accountsOfMonth: ((Int) -> List<Account>)? = null
    val failingMonths: MutableSet<Int> = ConcurrentHashMap.newKeySet()
    val gatesOfMonths = ConcurrentHashMap<Int, CompletableDeferred<Unit>>()

    override suspend fun getAccounts(): Response<List<Account>> {
        val month = MonthSelector.month
        loads += 1
        loadMonths += month
        gate?.await()
        gatesOfMonths[month]?.await()
        if (failure || month in failingMonths) return serverError()
        return Response.success(accountsOfMonth?.invoke(month) ?: accounts)
    }

    /** The operations of the account; null stands for one outcome of the asked account. */
    @Volatile var operations: List<AccountOperation>? = null
    @Volatile var operationsFailure = false

    /** Holds the loads of operations until completed. */
    @Volatile var operationsGate: CompletableDeferred<Unit>? = null

    override suspend fun getAccountOperations(accountId: Int): Response<List<AccountOperation>> {
        operationMonths += MonthSelector.month
        operationLoads += 1
        operationsGate?.await()
        if (operationsFailure) return serverError()
        return Response.success(
            operations ?: listOf(AccountOperation(1, "2026-01-15", BigDecimal("1.00"), accountId, "OUTCOME"))
        )
    }

    @Volatile var incomeTypes = listOf(IncomeType(1, "Salary"))
    @Volatile var invoices = emptyList<AccountInvoice>()

    override suspend fun getIncomeTypes(): Response<List<IncomeType>> = Response.success(incomeTypes)

    override suspend fun addAccountIncome(request: AccountIncomeRequest): Response<List<AccountIncome>> {
        addedIncome += request
        accountsAfterIncome?.let { accounts = it }
        return Response.success(emptyList())
    }

    @Volatile var invoiceLoads = 0
    @Volatile var invoicesFailure = false

    /** Holds the loads of expenses until completed. */
    @Volatile var invoicesGate: CompletableDeferred<Unit>? = null

    override suspend fun getAccountInvoices(accountId: Int): Response<List<AccountInvoice>> {
        invoiceLoads += 1
        invoicesGate?.await()
        return if (invoicesFailure) serverError() else Response.success(invoices)
    }

    @Volatile var incomes = emptyList<AccountIncome>()
    @Volatile var incomeLoads = 0
    @Volatile var incomesFailure = false

    /** Holds the loads of incomes until completed. */
    @Volatile var incomesGate: CompletableDeferred<Unit>? = null

    override suspend fun getAccountIncome(accountId: Int): Response<List<AccountIncome>> {
        incomeLoads += 1
        incomesGate?.await()
        return if (incomesFailure) serverError() else Response.success(incomes)
    }
    val transfers = CopyOnWriteArrayList<TransferMoneyRequest>()

    override suspend fun transferMoney(request: TransferMoneyRequest): Response<UpdateAccountResponse> {
        transfers += request
        return Response.success(UpdateAccountResponse(request.accountId.toLong(), "Main", BigDecimal.ZERO))
    }

    override suspend fun updateAccount(
        accountId: Int,
        updateAccountRequest: UpdateAccountRequest
    ): Response<UpdateAccountResponse> = unused()

    private fun unused(): Nothing = error("Not used by these screens")
}

/** The month is read when a request is made, as the real helper does. */
private class ClientFixesBudgets : BudgetApiHelper {
    @Volatile var loads = 0
    @Volatile var recalculations = 0
    @Volatile var failure = false

    /** Holds recalculations until completed. */
    @Volatile var gate: CompletableDeferred<Unit>? = null

    override suspend fun getBudgets(): Response<Budget> {
        loads += 1
        return Response.success(
            if (MonthSelector.month == 0) budget(LOADED_NOW, "1000.00") else budget(LOADED_PREVIOUS, "1100.00")
        )
    }

    override suspend fun recalculateBudgets(): Response<Budget> {
        recalculations += 1
        gate?.await()
        return if (failure) serverError() else Response.success(budget(RECALCULATED, "2000.00"))
    }

    override suspend fun updateBudget(updateBudgetRequest: UpdateBudgetRequest): Response<UpdateBudgetResponse> =
        error("Not used by these tests")

    override suspend fun getBudgetItems(budgetId: Int): Response<List<InvoiceDetails>> =
        error("Not used by these tests")

    private fun budget(category: String, earned: String) = Budget(
        totalSpend = BigDecimal("10.00"),
        totalPlanned = BigDecimal("20.00"),
        totalEarned = BigDecimal(earned),
        budgets = listOf(MonthBudget(1, category, BigDecimal("1.00"), BigDecimal("2.00"), 50))
    )
}

private class ClientFixesInvoices : InvoiceApiHelper {
    val moves = CopyOnWriteArrayList<UpdateInvoiceAccountRequest>()

    override suspend fun updateInvoiceAccount(
        updateInvoiceAccountRequest: UpdateInvoiceAccountRequest
    ): Response<AccountInvoice> {
        moves += updateInvoiceAccountRequest
        return Response.success(AccountInvoice(31, "Groceries", "2026-01-15", BigDecimal("12.00"), "Savings"))
    }

    @Volatile var details = emptyList<InvoiceDetails>()
    @Volatile var detailsFailure = false

    /** Holds the loads of details until completed. */
    @Volatile var detailsGate: CompletableDeferred<Unit>? = null
    val detailsAsked = CopyOnWriteArrayList<Long>()

    override suspend fun getInvoiceDetails(invoiceId: Long): Response<List<InvoiceDetails>> {
        detailsAsked += invoiceId
        detailsGate?.await()
        return if (detailsFailure) serverError() else Response.success(details)
    }

    override suspend fun createNewInvoice(newInvoiceRequest: NewInvoiceRequest): Response<CreateInvoiceResponse> =
        error("Not used by these tests")

    val deleted = CopyOnWriteArrayList<Long>()

    override suspend fun deleteInvoice(invoiceId: Long): Response<Void> {
        deleted += invoiceId
        return Response.success(null)
    }
}
