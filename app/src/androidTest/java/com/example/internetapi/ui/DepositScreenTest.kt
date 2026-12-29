package com.example.internetapi.ui

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.internetapi.R
import com.example.internetapi.api.AccountApiHelper
import com.example.internetapi.api.DepositApiHelper
import com.example.internetapi.config.formatMoney
import com.example.internetapi.models.Account
import com.example.internetapi.models.AccountIncome
import com.example.internetapi.models.AccountIncomeRequest
import com.example.internetapi.models.AccountInvoice
import com.example.internetapi.models.AccountOperation
import com.example.internetapi.models.CloseDepositRequest
import com.example.internetapi.models.ClosedDeposit
import com.example.internetapi.models.CreateDepositRequest
import com.example.internetapi.models.DepositDetails
import com.example.internetapi.models.DepositProfit
import com.example.internetapi.models.IncomeType
import com.example.internetapi.models.TransferMoneyRequest
import com.example.internetapi.models.UpdateAccountRequest
import com.example.internetapi.models.UpdateAccountResponse
import com.example.internetapi.models.UpdateDepositRequest
import com.example.internetapi.repository.AccountRepository
import com.example.internetapi.repository.DepositRepository
import com.example.internetapi.ui.viewModel.AccountViewModel
import com.example.internetapi.ui.viewModel.DepositViewModel
import kotlinx.coroutines.CompletableDeferred
import okhttp3.ResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.Response
import java.math.BigDecimal
import java.net.SocketTimeoutException
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/** Runs the screen on fake API helpers, so no server is contacted. */
@RunWith(AndroidJUnit4::class)
class DepositScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val deposits = FakeDeposits()
    private val accounts = FakeAccounts()

    @Before
    fun openScreen() {
        val depositViewModel = DepositViewModel(DepositRepository(deposits))
        val accountViewModel = AccountViewModel(AccountRepository(accounts))
        composeRule.setContent {
            MaterialTheme { DepositScreen(depositViewModel, accountViewModel) }
        }
        waitForText("Lokata A")
        expandDetails()
    }

    @Test
    fun activeList_showsBothOutcomesAndLoss() {
        listOf("104.85", "10104.85", "14.56", "10014.56", "90.29").forEach {
            composeRule.onNodeWithText(money(it)).performScrollTo().assertIsDisplayed()
        }
        composeRule.onNodeWithText("Main").assertIsDisplayed()
    }

    @Test
    fun closedList_showsActualInterestAndTax() {
        composeRule.onNodeWithText(text(R.string.deposits_closed)).performClick()

        waitForText("Lokata B")
        listOf("20.00", "3.80", "16.20", "5016.20").forEach {
            composeRule.onNodeWithText(money(it)).assertIsDisplayed()
        }
    }

    @Test
    fun addButton_isAnIcon() {
        composeRule.onNodeWithContentDescription("Dodaj").assertIsDisplayed()
        composeRule.onNodeWithText("+", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun activeCard_showsItsDatesInPolish() {
        listOf("1 grudnia 2026", "1 marca 2027").forEach {
            composeRule.onNodeWithText(it).performScrollTo().assertIsDisplayed()
        }
        composeRule.onNodeWithText("2027-03-01").assertDoesNotExist()
    }

    @Test
    fun closedCard_showsItsDatesInPolish() {
        composeRule.onNodeWithText(text(R.string.deposits_closed)).performClick()
        waitForText("Lokata B")

        listOf("1 stycznia 2026", "1 czerwca 2026", "10 lutego 2026").forEach {
            composeRule.onNodeWithText(it).assertExists()
        }
        composeRule.onNodeWithText("2026-02-10").assertDoesNotExist()
    }

    @Test
    fun autoRenewSwitch_updatesDeposit() {
        composeRule.onNodeWithTag(DepositTestTags.AutoRenew).performScrollTo().assertIsOff().performClick()

        composeRule.waitUntil(TIMEOUT) { deposits.updated != null }
        composeRule.waitForIdle()
        assertEquals(1L to UpdateDepositRequest(true), deposits.updated)
        composeRule.onNodeWithTag(DepositTestTags.AutoRenew).assertIsOn()
    }

    @Test
    fun close_sendsBankValuesAndReloadsBalances() {
        openCloseDialog()
        composeRule.onNodeWithText(text(R.string.deposit_bank_interest)).performScrollTo().performTextInput("20,00")
        composeRule.onNodeWithText(text(R.string.deposit_bank_tax)).performScrollTo().performTextInput("3,80")
        val loadsBefore = accounts.loads
        composeRule.onNodeWithTag(DepositTestTags.CloseConfirm).performClick()

        waitForText(text(R.string.deposits_empty_active))
        assertEquals(1L to CloseDepositRequest(BigDecimal("20.00"), BigDecimal("3.80")), deposits.closedRequest)
        composeRule.waitUntil(TIMEOUT) { accounts.loads > loadsBefore }
    }

    @Test
    fun close_isNotSentWithoutConfirmation() {
        openCloseDialog()
        composeRule.onNodeWithText(text(R.string.cancel)).performClick()

        composeRule.onNodeWithTag(DepositTestTags.CloseConfirm).assertDoesNotExist()
        assertNull(deposits.closedRequest)
    }

    @Test
    fun close_showsApiMessageInDialog() {
        deposits.failure = """{"code":"BAD_REQUEST","message":"Deposit is already closed"}"""
        openCloseDialog()
        composeRule.onNodeWithTag(DepositTestTags.CloseConfirm).performClick()

        waitForText(context.getString(R.string.error_deposit_close, "Deposit is already closed"))
    }

    @Test
    fun create_showsTheChosenStartDayInPolish() {
        composeRule.onNodeWithContentDescription(text(R.string.add_action)).performClick()
        composeRule.onNode(inCreateForm(text(R.string.deposit_today))).performScrollTo().performClick()
        onView(withId(android.R.id.button1)).perform(click())

        composeRule.onNode(inCreateForm(polishDate(LocalDate.now()))).assertExists()
        composeRule.onNode(inCreateForm(LocalDate.now().toString())).assertDoesNotExist()
    }

    private fun inCreateForm(value: String) =
        hasText(value) and hasAnyAncestor(hasTestTag(DepositTestTags.Form))

    @Test
    fun create_validatesThenSendsRequestAndReloadsBalances() {
        composeRule.onNodeWithContentDescription(text(R.string.add_action)).performClick()
        composeRule.onNodeWithText(text(R.string.save)).performScrollTo().performClick()
        waitForText(text(R.string.error_deposit_name))
        assertNull(deposits.created)

        fillForm("Main")
        composeRule.onNode(inCreateForm(polishDate(LocalDate.now().plusMonths(3)))).assertExists()
        val loadsBefore = accounts.loads
        composeRule.onNodeWithText(text(R.string.save)).performScrollTo().performClick()

        waitForText("Nowa")
        assertEquals(
            CreateDepositRequest(
                name = "Nowa",
                accountId = 2,
                amount = BigDecimal("1000.50"),
                annualRate = BigDecimal("5.25"),
                endDate = LocalDate.now().plusMonths(3).toString(),
                startDate = null,
                autoRenew = false,
                earlyCloseInterestPercent = BigDecimal.ZERO,
                deductFromAccount = true
            ),
            deposits.created
        )
        composeRule.waitUntil(TIMEOUT) { accounts.loads > loadsBefore }
    }

    @Test
    fun closedList_doesNotDescribePayoutAsReturned() {
        composeRule.onNodeWithText(text(R.string.deposits_closed)).performClick()

        waitForText("Lokata B")
        composeRule.onNodeWithText(text(R.string.deposit_total)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.deposit_returned)).assertDoesNotExist()
    }

    @Test
    fun autoRenewFailure_showsApiMessageAndKeepsServerValue() {
        deposits.failure = errorBody("Deposit does not exist or is already closed")
        composeRule.onNodeWithTag(DepositTestTags.AutoRenew).performScrollTo().performClick()

        waitForText(context.getString(R.string.error_deposit_update, "Deposit does not exist or is already closed"))
        composeRule.onNodeWithTag(DepositTestTags.AutoRenew).assertIsOff().assertIsEnabled()
    }

    @Test
    fun closeDialog_showsOutcomeIfClosedToday() {
        openCloseDialog()

        listOf("17.98", "3.42", "14.56", "10014.56", "90.29").forEach {
            composeRule.onNode(hasText(money(it)) and hasAnyAncestor(isDialog())).assertExists()
        }
    }

    @Test
    fun close_withInvalidBankValuesIsNotSent() {
        openCloseDialog()
        composeRule.onNodeWithText(text(R.string.deposit_bank_tax)).performScrollTo().performTextInput("3,80")
        composeRule.onNodeWithTag(DepositTestTags.CloseConfirm).performClick()

        waitForText(text(R.string.error_deposit_tax_without_interest))
        assertEquals(0, deposits.closeCalls.size)
    }

    @Test
    fun closeFailure_keepsBankValuesForRetry() {
        deposits.failure = errorBody("Try later")
        openCloseDialog()
        composeRule.onNodeWithText(text(R.string.deposit_bank_interest)).performScrollTo().performTextInput("20,00")
        composeRule.onNodeWithText(text(R.string.deposit_bank_tax)).performScrollTo().performTextInput("3,80")
        composeRule.onNodeWithTag(DepositTestTags.CloseConfirm).performClick()
        waitForText(context.getString(R.string.error_deposit_close, "Try later"))

        deposits.failure = null
        composeRule.onNodeWithTag(DepositTestTags.CloseConfirm).performClick()

        waitForText(text(R.string.deposits_empty_active))
        val expected = 1L to CloseDepositRequest(BigDecimal("20.00"), BigDecimal("3.80"))
        assertEquals(listOf(expected, expected), deposits.closeCalls.toList())
    }

    /** The reload after the error removes the deposit from the list, but the user must still learn what happened. */
    @Test
    fun closeFailure_messageStaysVisibleWhenDepositIsGoneAfterReload() {
        openCloseDialog()
        deposits.active = emptyList()
        deposits.failure = errorBody("Deposit is already closed")
        composeRule.onNodeWithTag(DepositTestTags.CloseConfirm).performClick()

        waitForText(text(R.string.deposits_empty_active))
        waitForText(context.getString(R.string.error_deposit_close, "Deposit is already closed"))
    }

    @Test
    fun close_isSentOnceWhilePending() {
        val gate = CompletableDeferred<Unit>().also { deposits.gate = it }
        openCloseDialog()
        composeRule.onNodeWithTag(DepositTestTags.CloseConfirm).performClick()
        composeRule.waitUntil(TIMEOUT) { deposits.closeCalls.isNotEmpty() }
        composeRule.onNodeWithTag(DepositTestTags.CloseConfirm).assertIsNotEnabled().performClick()

        gate.complete(Unit)
        waitForText(text(R.string.deposits_empty_active))
        assertEquals(1, deposits.closeCalls.size)
    }

    @Test
    fun close_isSentOnceForTwoTapsBeforeRecomposition() {
        val gate = CompletableDeferred<Unit>().also { deposits.gate = it }
        openCloseDialog()
        composeRule.onNodeWithTag(DepositTestTags.CloseConfirm).clickTwiceBeforeRecomposition()

        composeRule.waitUntil(TIMEOUT) { deposits.closeCalls.isNotEmpty() }
        gate.complete(Unit)
        composeRule.waitForIdle()
        assertEquals(1, deposits.closeCalls.size)
    }

    @Test
    fun create_isSentOnceWhilePending() {
        val gate = CompletableDeferred<Unit>().also { deposits.gate = it }
        openFilledForm()
        composeRule.onNodeWithText(text(R.string.save)).performScrollTo().performClick()
        composeRule.waitUntil(TIMEOUT) { deposits.createCalls.isNotEmpty() }
        composeRule.onNodeWithText(text(R.string.save)).assertIsNotEnabled().performClick()

        gate.complete(Unit)
        waitForText("Nowa")
        assertEquals(1, deposits.createCalls.size)
    }

    @Test
    fun create_isSentOnceForTwoTapsBeforeRecomposition() {
        val gate = CompletableDeferred<Unit>().also { deposits.gate = it }
        openFilledForm()
        composeRule.onNodeWithText(text(R.string.save)).performScrollTo().clickTwiceBeforeRecomposition()

        composeRule.waitUntil(TIMEOUT) { deposits.createCalls.isNotEmpty() }
        gate.complete(Unit)
        composeRule.waitForIdle()
        assertEquals(1, deposits.createCalls.size)
    }

    /** All fields differ from their defaults, so a lost value changes the second request. */
    @Test
    fun createFailure_showsApiMessageAndKeepsAllValuesForRetry() {
        deposits.failure = errorBody("Account does not exist or has insufficient funds")
        openFilledForm(account = "Savings")
        type(R.string.deposit_early_percent, "50")
        closeSoftKeyboard()
        formSwitch(0).performScrollTo().assertIsOff().performClick()
        formSwitch(1).performScrollTo().assertIsOn().performClick()
        composeRule.onNodeWithText(text(R.string.save)).performScrollTo().performClick()
        waitForText(
            context.getString(R.string.error_deposit_create, "Account does not exist or has insufficient funds")
        )

        deposits.failure = null
        composeRule.onNodeWithText(text(R.string.save)).performScrollTo().performClick()

        waitForText("Nowa")
        val expected = CreateDepositRequest(
            name = "Nowa",
            accountId = 7,
            amount = BigDecimal("1000.50"),
            annualRate = BigDecimal("5.25"),
            endDate = LocalDate.now().plusMonths(3).toString(),
            startDate = null,
            autoRenew = true,
            earlyCloseInterestPercent = BigDecimal("50"),
            deductFromAccount = false
        )
        assertEquals(listOf(expected, expected), deposits.createCalls.toList())
    }

    private fun openFilledForm(account: String = "Main") {
        composeRule.onNodeWithContentDescription(text(R.string.add_action)).performClick()
        fillForm(account)
    }

    private fun fillForm(account: String) {
        type(R.string.deposit_name, "Nowa")
        type(R.string.deposit_amount, "1000,50")
        type(R.string.deposit_rate, "5,25")
        closeSoftKeyboard()
        composeRule.onAllNodesWithText(text(R.string.deposit_choose))[0].performScrollTo().performClick()
        composeRule.onNodeWithText("$account (", substring = true).performClick()
        composeRule.onNodeWithText(text(R.string.deposit_choose)).performScrollTo().performClick()
        onView(withId(android.R.id.button1)).perform(click())
    }

    /** Form switches in order: auto-renew, deduct from account. */
    private fun formSwitch(index: Int) =
        composeRule.onAllNodes(isToggleable() and hasAnyAncestor(hasTestTag(DepositTestTags.Form)))[index]

    /** Two taps handled in one frame, before the button can be redrawn as disabled. */
    private fun SemanticsNodeInteraction.clickTwiceBeforeRecomposition() {
        val onClick = fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        composeRule.runOnUiThread {
            onClick()
            onClick()
        }
    }

    private fun errorBody(message: String) = """{"code":"BAD_REQUEST","message":"$message"}"""

    /** The rows and actions of an active card are shown only after its details are opened. */
    private fun expandDetails() {
        val show = hasText("Pokaż szczegóły") and hasClickAction()
        if (composeRule.onAllNodes(show).fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNode(show).performScrollTo().performClick()
            composeRule.waitForIdle()
        }
    }

    private fun openCloseDialog() {
        composeRule.onNode(hasText(text(R.string.deposit_close)) and hasClickAction()).performScrollTo().performClick()
        composeRule.onNodeWithText(text(R.string.deposit_close_bank_hint)).assertExists()
    }

    private fun type(label: Int, value: String) {
        composeRule.onNodeWithText(text(label)).performScrollTo().performTextInput(value)
    }

    private fun waitForText(value: String) {
        composeRule.waitUntil(TIMEOUT) { composeRule.onAllNodesWithText(value).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun text(id: Int) = context.getString(id)

    private fun money(value: String) = formatMoney(BigDecimal(value))

    private companion object {
        const val TIMEOUT = 5_000L
    }
}

/** Covers the first load, which has to be prepared before the screen is opened. */
@RunWith(AndroidJUnit4::class)
class DepositScreenLoadTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val deposits = FakeDeposits()
    private val accounts = FakeAccounts()

    @Test
    fun emptyActiveList_showsEmptyState() {
        deposits.active = emptyList()
        openScreen()

        waitForText(context.getString(R.string.deposits_empty_active))
    }

    @Test
    fun activeLoadError_isNotShownAsEmptyList() {
        deposits.activeLoadFailure = LOAD_ERROR
        openScreen()

        waitForText(context.getString(R.string.error_deposit_load, "Database is down"))
        composeRule.onNodeWithText(context.getString(R.string.deposits_empty_active)).assertDoesNotExist()
    }

    @Test
    fun closedLoadError_isNotShownAsEmptyList() {
        deposits.closedLoadFailure = LOAD_ERROR
        openScreen()
        composeRule.onNodeWithText(context.getString(R.string.deposits_closed)).performClick()

        waitForText(context.getString(R.string.error_deposit_load, "Database is down"))
        composeRule.onNodeWithText(context.getString(R.string.deposits_empty_closed)).assertDoesNotExist()
    }

    @Test
    fun activeLoadError_staysWithRetryUntilALoadSucceeds() {
        val message = context.getString(R.string.error_deposit_load, "Database is down")
        deposits.activeLoadFailure = LOAD_ERROR
        openScreen()
        composeRule.awaitLoadError(message)
        composeRule.onNodeWithText(context.getString(R.string.deposits_empty_active)).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(context.getString(R.string.deposit_add)).assertIsDisplayed()

        val gate = CompletableDeferred<Unit>().also { deposits.loadGate = it }
        deposits.activeLoadFailure = null
        composeRule.retry { deposits.loads }
        composeRule.assertNoLoadError(message)

        gate.complete(Unit)
        waitForText("Lokata A")
        composeRule.assertNoLoadError(message)
    }

    @Test
    fun closedLoadError_staysWithRetryUntilALoadSucceeds() {
        val message = context.getString(R.string.error_deposit_load, "Database is down")
        deposits.closedLoadFailure = LOAD_ERROR
        openScreen()
        composeRule.onNodeWithText(context.getString(R.string.deposits_closed)).performClick()
        composeRule.awaitLoadError(message)
        composeRule.onNodeWithText(context.getString(R.string.deposits_empty_closed)).assertDoesNotExist()

        val gate = CompletableDeferred<Unit>().also { deposits.closedGate = it }
        deposits.closedLoadFailure = null
        composeRule.retry { deposits.closedLoads }
        composeRule.assertNoLoadError(message)

        gate.complete(Unit)
        waitForText(deposits.closed.first().name)
        composeRule.assertNoLoadError(message)
    }

    @Test
    fun accountsLoadError_isReportedAndDepositsStayVisible() {
        accounts.failure = LOAD_ERROR
        openScreen()

        waitForText(context.getString(R.string.error_deposit_accounts, "Database is down"))
        composeRule.onNodeWithText("Lokata A").assertIsDisplayed()
    }

    @Test
    fun closedList_labelsRenewedDeposit() {
        deposits.closed = listOf(closedDeposit.copy(renewedDepositId = 10))
        openClosedList()

        assertRenewed("Lokata B")
    }

    @Test
    fun closedList_labelsPaidOutDeposit() {
        deposits.closed = listOf(closedDeposit.copy(renewedDepositId = null))
        openClosedList()

        assertPaidOut("Lokata B")
    }

    @Test
    fun closedList_labelsEachDepositOnItsOwnCard() {
        deposits.closed = listOf(
            closedDeposit.copy(id = 20, name = "Wypłacona 1", renewedDepositId = null),
            closedDeposit.copy(id = 21, name = "Odnowiona 1", renewedDepositId = 30),
            closedDeposit.copy(id = 22, name = "Wypłacona 2", renewedDepositId = null),
            closedDeposit.copy(id = 23, name = "Odnowiona 2", renewedDepositId = 31)
        )
        openClosedList()

        assertPaidOut("Wypłacona 1")
        assertRenewed("Odnowiona 1")
        assertPaidOut("Wypłacona 2")
        assertRenewed("Odnowiona 2")
    }

    /** Each deposit in a renewal chain points only to its direct successor, which may be closed as well. */
    @Test
    fun closedList_labelsClosedSuccessorByItsOwnField() {
        deposits.closed = listOf(
            closedDeposit.copy(id = 12, name = "Ogniwo 3", renewedDepositId = null),
            closedDeposit.copy(id = 11, name = "Ogniwo 2", renewedDepositId = 12),
            closedDeposit.copy(id = 10, name = "Ogniwo 1", renewedDepositId = 11)
        )
        openClosedList()

        assertPaidOut("Ogniwo 3")
        assertRenewed("Ogniwo 2")
        assertRenewed("Ogniwo 1")
    }

    /** The active deposit is the successor of a closed one, which must not label its card. */
    @Test
    fun activeList_showsNoClosedLabels() {
        deposits.closed = listOf(
            closedDeposit.copy(renewedDepositId = 1),
            closedDeposit.copy(id = 8, name = "Lokata C", renewedDepositId = null)
        )
        openScreen()

        waitForText("Lokata A")
        composeRule.waitForIdle()
        composeRule.onNodeWithText(context.getString(R.string.deposit_renewed)).assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.deposit_paid_out)).assertDoesNotExist()
    }

    private fun openClosedList() {
        openScreen()
        composeRule.onNodeWithText(context.getString(R.string.deposits_closed)).performClick()
        waitForText(deposits.closed.first().name)
    }

    private fun assertRenewed(name: String) = assertCard(name, R.string.deposit_renewed, R.string.deposit_paid_out)

    private fun assertPaidOut(name: String) = assertCard(name, R.string.deposit_paid_out, R.string.deposit_renewed)

    private fun assertCard(name: String, shownLabel: Int, absentLabel: Int) {
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(name))
        onCard(name, shownLabel).assertExists()
        onCard(name, absentLabel).assertDoesNotExist()
        onCard(name, R.string.deposit_total).assertExists()
    }

    /** Texts of one card are siblings, because each Card is a semantics node of its own. */
    private fun onCard(name: String, label: Int) =
        composeRule.onNode(hasText(context.getString(label)) and hasAnySibling(hasText(name)))

    private fun openScreen() {
        val depositViewModel = DepositViewModel(DepositRepository(deposits))
        val accountViewModel = AccountViewModel(AccountRepository(accounts))
        composeRule.setContent {
            MaterialTheme { DepositScreen(depositViewModel, accountViewModel) }
        }
    }

    private fun waitForText(value: String) {
        composeRule.waitUntil(5_000L) { composeRule.onAllNodesWithText(value).fetchSemanticsNodes().isNotEmpty() }
    }

    private companion object {
        const val LOAD_ERROR = """{"code":"INTERNAL_ERROR","message":"Database is down"}"""
    }
}

/** Active cards show a summary until their details are opened. */
@RunWith(AndroidJUnit4::class)
class DepositScreenCardsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val deposits = FakeDeposits()
    private val accounts = FakeAccounts()

    @Test
    fun activeCard_isCollapsedByDefault() {
        openScreen()

        summaryTexts("10000.00").forEach { composeRule.onNodeWithText(it).assertIsDisplayed() }
        composeRule.onNodeWithText("Pokaż szczegóły").assertIsDisplayed()
        composeRule.onNodeWithText("Ukryj szczegóły").assertDoesNotExist()
        assertDetails(shown = false)
    }

    @Test
    fun activeCard_showsAllRowsAndActionsOnlyWhileExpanded() {
        openScreen()

        toggle("Pokaż szczegóły", "Lokata A")
        assertDetails(shown = true)
        summaryTexts("10000.00").forEach { composeRule.onNodeWithText(it).assertExists() }

        toggle("Ukryj szczegóły", "Lokata A")
        assertDetails(shown = false)
    }

    @Test
    fun expandedCard_isPerCardAndSurvivesRecreationAndReload() {
        deposits.active = listOf(depositOf(1, "Lokata A"), depositOf(4, "Lokata C"))
        val owner = CardsLifecycle()
        composeRule.runOnUiThread { owner.registry.currentState = Lifecycle.State.RESUMED }
        val depositViewModel = DepositViewModel(DepositRepository(deposits))
        val accountViewModel = AccountViewModel(AccountRepository(accounts))
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                MaterialTheme { DepositScreen(depositViewModel, accountViewModel) }
            }
        }
        waitForText("Lokata A")
        toggle("Pokaż szczegóły", "Lokata A")
        assertButton("Pokaż szczegóły", "Lokata C")

        restorationTester.emulateSavedInstanceStateRestore()
        waitForText("Lokata A")
        assertButton("Ukryj szczegóły", "Lokata A")
        assertButton("Pokaż szczegóły", "Lokata C")

        deposits.active = listOf(
            depositOf(1, "Lokata A").copy(name = "Lokata po zmianie"),
            depositOf(4, "Lokata C")
        )
        composeRule.runOnUiThread {
            owner.registry.currentState = Lifecycle.State.CREATED
            owner.registry.currentState = Lifecycle.State.RESUMED
        }
        waitForText("Lokata po zmianie")
        assertButton("Ukryj szczegóły", "Lokata po zmianie")
        assertButton("Pokaż szczegóły", "Lokata C")
    }

    @Test
    fun closedCard_hasNoDetailsButton() {
        openScreen()
        composeRule.onNodeWithText(context.getString(R.string.deposits_closed)).performClick()
        waitForText("Lokata B")

        composeRule.onNodeWithText(context.getString(R.string.deposit_closed_date)).assertExists()
        composeRule.onNodeWithText("Pokaż szczegóły").assertDoesNotExist()
        composeRule.onNodeWithText("Ukryj szczegóły").assertDoesNotExist()
    }

    /** Name, summary line, end date and net profit at maturity. */
    private fun summaryTexts(amount: String) = listOf(
        "Lokata A",
        context.getString(R.string.deposit_summary, money(amount), formatPercent(BigDecimal("5.25"))),
        context.getString(R.string.deposit_end_date),
        "1 marca 2027",
        money("104.85")
    )

    private fun assertDetails(shown: Boolean) {
        val texts = listOf(
            R.string.deposit_account, R.string.deposit_start_date, R.string.deposit_accrued,
            R.string.deposit_lost, R.string.deposit_auto_renew, R.string.deposit_close
        ).map { context.getString(it) } + listOf("35.96", "10104.85", "14.56", "90.29").map { money(it) }
        texts.forEach {
            val count = composeRule.onAllNodesWithText(it).fetchSemanticsNodes().size
            assertEquals("Nodes with $it", if (shown) 1 else 0, count)
        }
        val switches = composeRule.onAllNodes(hasTestTag(DepositTestTags.AutoRenew)).fetchSemanticsNodes().size
        assertEquals(if (shown) 1 else 0, switches)
    }

    private fun button(label: String, name: String) =
        hasText(label) and hasClickAction() and hasAnySibling(hasText(name))

    private fun assertButton(label: String, name: String) {
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(name))
        composeRule.onNode(button(label, name)).assertExists()
    }

    private fun toggle(label: String, name: String) {
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(name))
        composeRule.onNode(button(label, name)).performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
    }

    private fun openScreen() {
        val depositViewModel = DepositViewModel(DepositRepository(deposits))
        val accountViewModel = AccountViewModel(AccountRepository(accounts))
        composeRule.setContent {
            MaterialTheme { DepositScreen(depositViewModel, accountViewModel) }
        }
        waitForText("Lokata A")
        composeRule.waitForIdle()
    }

    private fun waitForText(value: String) {
        composeRule.waitUntil(5_000L) { composeRule.onAllNodesWithText(value).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun money(value: String) = formatMoney(BigDecimal(value))
}

private class CardsLifecycle : LifecycleOwner {
    val registry = LifecycleRegistry(this)

    override val lifecycle: Lifecycle get() = registry
}

/** The key which lets the server save a repeated request of one open form only once. */
@RunWith(AndroidJUnit4::class)
class DepositScreenRequestKeyTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val deposits = FakeDeposits()
    private val accounts = FakeAccounts()

    @Test
    fun create_sendsOneKeyOnEveryRetryOfTheOpenForm() {
        openScreen()
        openFilledForm()

        deposits.failure = errorBody("Try later")
        save()
        waitForText(context.getString(R.string.error_deposit_create, "Try later"))

        deposits.failure = null
        deposits.createException = SocketTimeoutException("timeout")
        save()
        waitForText(context.getString(R.string.error_deposit_create, "timeout"))

        deposits.createException = null
        deposits.failure = errorBody(KEY_USED)
        deposits.createFailureStatus = 409
        val depositLoads = deposits.loads
        val accountLoads = accounts.loads
        save()
        waitForText(context.getString(R.string.error_deposit_create, KEY_USED))
        composeRule.waitUntil(TIMEOUT) { deposits.loads > depositLoads && accounts.loads > accountLoads }

        // Neither the conflict nor corrected values replace the key.
        deposits.failure = null
        composeRule.onNodeWithText(text(R.string.deposit_amount)).performScrollTo().performTextReplacement("900")
        closeSoftKeyboard()
        save()
        waitForText(text(R.string.success_deposit_created))

        assertEquals(
            listOf("1000.50", "1000.50", "1000.50", "900").map { BigDecimal(it) },
            deposits.createCalls.map { it.amount }
        )
        assertSameUuid(4)
    }

    @Test
    fun create_keepsKeyWhenRecreatedWhileTheRequestIsPending() {
        val restorationTester = openRestorableScreen()
        openFilledForm()
        val gate = CompletableDeferred<Unit>().also { deposits.gate = it }
        save()
        composeRule.waitUntil(TIMEOUT) { deposits.createKeys.size == 1 }

        restorationTester.emulateSavedInstanceStateRestore()

        waitForForm()
        save()
        composeRule.waitUntil(TIMEOUT) { deposits.createKeys.size == 2 }
        gate.complete(Unit)
        waitForText(text(R.string.success_deposit_created))
        assertSameUuid(2)
    }

    @Test
    fun create_keepsKeyWhenListsLoadSlowlyAfterRecreation() {
        val restorationTester = openRestorableScreen()
        openFilledForm()
        val createGate = CompletableDeferred<Unit>().also { deposits.gate = it }
        save()
        composeRule.waitUntil(TIMEOUT) { deposits.createKeys.size == 1 }
        val depositGate = CompletableDeferred<Unit>().also { deposits.loadGate = it }
        val accountGate = CompletableDeferred<Unit>().also { accounts.gate = it }
        val depositLoads = deposits.loads
        val accountLoads = accounts.loads

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitUntil(TIMEOUT) { deposits.loads > depositLoads && accounts.loads > accountLoads }
        composeRule.waitForIdle()
        depositGate.complete(Unit)
        accountGate.complete(Unit)

        waitForForm()
        composeRule.waitForIdle()
        save()
        composeRule.waitUntil(TIMEOUT) { deposits.createKeys.size == 2 }
        createGate.complete(Unit)
        waitForText(text(R.string.success_deposit_created))
        assertSameUuid(2)
    }

    @Test
    fun create_usesNewKeyAfterCancelBackAndSuccess() {
        openScreen()
        deposits.failure = errorBody("Try later")
        openFilledForm()
        saveAndFail()
        composeRule.onNodeWithText(text(R.string.cancel)).performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithTag(DepositTestTags.Form).assertDoesNotExist()

        openFilledForm()
        saveAndFail()
        pressBack()
        composeRule.onNodeWithTag(DepositTestTags.Form).assertDoesNotExist()

        deposits.failure = null
        openFilledForm()
        save()
        composeRule.waitUntil(TIMEOUT) { deposits.createKeys.size == 3 }
        waitForText("Nowa")

        openFilledForm()
        save()
        composeRule.waitUntil(TIMEOUT) { deposits.createKeys.size == 4 }

        val keys = deposits.createKeys.toList()
        assertEquals("$keys", 4, keys.distinct().size)
        keys.forEach { assertEquals(it, UUID.fromString(it).toString()) }
    }

    private fun screen(): @Composable () -> Unit {
        val depositViewModel = DepositViewModel(DepositRepository(deposits))
        val accountViewModel = AccountViewModel(AccountRepository(accounts))
        return { MaterialTheme { DepositScreen(depositViewModel, accountViewModel) } }
    }

    private fun openScreen() {
        composeRule.setContent(screen())
        waitForText("Lokata A")
    }

    private fun openRestorableScreen(): StateRestorationTester {
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent(screen())
        waitForText("Lokata A")
        return restorationTester
    }

    /** A snackbar may cover the buttons, so they are not tapped. */
    private fun openFilledForm() {
        composeRule.onNodeWithContentDescription(text(R.string.add_action))
            .performSemanticsAction(SemanticsActions.OnClick)
        waitForForm()
        type(R.string.deposit_name, "Nowa")
        type(R.string.deposit_amount, "1000,50")
        type(R.string.deposit_rate, "5,25")
        closeSoftKeyboard()
        composeRule.onAllNodesWithText(text(R.string.deposit_choose))[0].performScrollTo().performClick()
        composeRule.onNodeWithText("Main (", substring = true).performClick()
        composeRule.onNodeWithText(text(R.string.deposit_choose)).performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        onView(withId(android.R.id.button1)).perform(click())
    }

    private fun type(label: Int, value: String) {
        composeRule.onNodeWithText(text(label)).performScrollTo().performTextInput(value)
    }

    private fun save() {
        composeRule.onNodeWithText(text(R.string.save)).performScrollTo()
            .assertIsEnabled()
            .performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun saveAndFail() {
        save()
        waitForText(context.getString(R.string.error_deposit_create, "Try later"))
        composeRule.waitForIdle()
    }

    private fun assertSameUuid(count: Int) {
        val keys = deposits.createKeys.toList()
        assertEquals("$keys", count, keys.size)
        assertEquals("$keys", 1, keys.distinct().size)
        assertEquals(keys.first(), UUID.fromString(keys.first()).toString())
    }

    private fun waitForForm() {
        composeRule.waitUntil(TIMEOUT) {
            composeRule.onAllNodes(hasTestTag(DepositTestTags.Form)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForText(value: String) {
        composeRule.waitUntil(TIMEOUT) { composeRule.onAllNodesWithText(value).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun errorBody(message: String) = """{"code":"BAD_REQUEST","message":"$message"}"""

    private fun text(id: Int) = context.getString(id)

    private companion object {
        const val TIMEOUT = 5_000L
        const val KEY_USED = "Idempotency-Key was already used for a different request"
    }
}

private fun depositOf(id: Long, name: String) = DepositDetails(
    id = id,
    name = name,
    accountId = 2,
    amount = BigDecimal("10000.00"),
    annualRate = BigDecimal("5.25"),
    startDate = "2026-12-01",
    endDate = "2027-03-01",
    autoRenew = false,
    earlyCloseInterestPercent = BigDecimal("50.00"),
    atMaturity = DepositProfit(BigDecimal("129.45"), BigDecimal("24.60"), BigDecimal("104.85"), BigDecimal("10104.85")),
    accruedInterest = BigDecimal("35.96"),
    ifClosedToday = DepositProfit(BigDecimal("17.98"), BigDecimal("3.42"), BigDecimal("14.56"), BigDecimal("10014.56")),
    lostNetInterest = BigDecimal("90.29")
)

private val closedDeposit = ClosedDeposit(
    id = 9,
    name = "Lokata B",
    accountId = 2,
    amount = BigDecimal("5000.00"),
    annualRate = BigDecimal("4.00"),
    startDate = "2026-01-01",
    endDate = "2026-06-01",
    closedDate = "2026-02-10",
    grossInterest = BigDecimal("20.00"),
    tax = BigDecimal("3.80"),
    netInterest = BigDecimal("16.20"),
    payout = BigDecimal("5016.20"),
    renewedDepositId = null
)

private class FakeDeposits : DepositApiHelper {
    val createCalls = CopyOnWriteArrayList<CreateDepositRequest>()
    val createKeys = CopyOnWriteArrayList<String>()
    @Volatile var loads = 0

    /** Holds the loads of active deposits until completed. */
    @Volatile var loadGate: CompletableDeferred<Unit>? = null

    /** Thrown by create instead of an answer, like a timeout. */
    @Volatile var createException: Exception? = null
    @Volatile var createFailureStatus = 400

    /** As the server does, a repeated key returns the saved deposit and saves nothing. */
    private val createdByKey = ConcurrentHashMap<String, DepositDetails>()
    val closeCalls = CopyOnWriteArrayList<Pair<Long, CloseDepositRequest>>()

    @Volatile var active = listOf(depositOf(1, "Lokata A"))
    @Volatile var closed = listOf(closedDeposit)
    @Volatile var activeLoadFailure: String? = null
    @Volatile var closedLoadFailure: String? = null

    /** Holds create and close requests until completed. */
    @Volatile var gate: CompletableDeferred<Unit>? = null

    /** Error body returned by create, update and close. */
    @Volatile var failure: String? = null
    @Volatile var created: CreateDepositRequest? = null
    @Volatile var updated: Pair<Long, UpdateDepositRequest>? = null
    @Volatile var closedRequest: Pair<Long, CloseDepositRequest>? = null

    override suspend fun getDeposits(): Response<List<DepositDetails>> {
        loads += 1
        loadGate?.await()
        return activeLoadFailure?.let { failed(it) } ?: Response.success(active)
    }

    @Volatile var closedLoads = 0

    /** Holds the loads of closed deposits until completed. */
    @Volatile var closedGate: CompletableDeferred<Unit>? = null

    override suspend fun getClosedDeposits(): Response<List<ClosedDeposit>> {
        closedLoads += 1
        closedGate?.await()
        return closedLoadFailure?.let { failed(it) } ?: Response.success(closed)
    }

    override suspend fun createDeposit(request: CreateDepositRequest, requestKey: String): Response<DepositDetails> {
        createKeys += requestKey
        createCalls += request
        gate?.await()
        createException?.let { throw it }
        failure?.let { return failed(it, createFailureStatus) }
        createdByKey[requestKey]?.let { return Response.success(it) }
        created = request
        val deposit = depositOf(3, request.name)
        // Another key after an earlier success must not duplicate the id, which is the key of the list.
        active = active.filterNot { it.id == deposit.id } + deposit
        createdByKey[requestKey] = deposit
        // The new deposit comes first, so it is visible without scrolling.
        active = active.sortedByDescending { it.id }
        return Response.success(deposit)
    }

    override suspend fun updateDeposit(id: Long, request: UpdateDepositRequest): Response<DepositDetails> {
        failure?.let { return failed(it) }
        updated = id to request
        return Response.success(active.first { it.id == id }.copy(autoRenew = request.autoRenew))
    }

    override suspend fun closeDeposit(id: Long, request: CloseDepositRequest): Response<ClosedDeposit> {
        closeCalls += id to request
        gate?.await()
        failure?.let { return failed(it) }
        closedRequest = id to request
        active = active.filterNot { it.id == id }
        return Response.success(closedDeposit)
    }
}

private fun <T> failed(body: String, status: Int = 400): Response<T> =
    Response.error(status, ResponseBody.create(null, body))

private class FakeAccounts : AccountApiHelper {
    @Volatile var loads = 0
    @Volatile var failure: String? = null

    /** Holds the loads until completed. */
    @Volatile var gate: CompletableDeferred<Unit>? = null

    override suspend fun getAccounts(): Response<List<Account>> {
        loads += 1
        gate?.await()
        failure?.let { return failed(it) }
        return Response.success(
            listOf(
                Account(2, "Main", BigDecimal("20000.00"), BigDecimal.ZERO, BigDecimal.ZERO),
                Account(7, "Savings", BigDecimal("500.00"), BigDecimal.ZERO, BigDecimal.ZERO)
            )
        )
    }

    override suspend fun getAccountInvoices(accountId: Int): Response<List<AccountInvoice>> = unused()
    override suspend fun getAccountIncome(accountId: Int): Response<List<AccountIncome>> = unused()
    override suspend fun addAccountIncome(request: AccountIncomeRequest): Response<List<AccountIncome>> = unused()
    override suspend fun transferMoney(request: TransferMoneyRequest): Response<UpdateAccountResponse> = unused()
    override suspend fun updateAccount(
        accountId: Int,
        updateAccountRequest: UpdateAccountRequest
    ): Response<UpdateAccountResponse> = unused()

    override suspend fun getIncomeTypes(): Response<List<IncomeType>> = unused()
    override suspend fun getAccountOperations(accountId: Int): Response<List<AccountOperation>> = unused()

    private fun unused(): Nothing = error("Not used by the deposits screen")
}
