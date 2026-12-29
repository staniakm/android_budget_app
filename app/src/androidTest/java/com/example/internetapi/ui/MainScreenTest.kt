package com.example.internetapi.ui

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.internetapi.api.AccountApiHelper
import com.example.internetapi.config.formatMoney
import com.example.internetapi.global.MonthSelector
import com.example.internetapi.models.Account
import com.example.internetapi.models.AccountIncome
import com.example.internetapi.models.AccountIncomeRequest
import com.example.internetapi.models.AccountInvoice
import com.example.internetapi.models.AccountOperation
import com.example.internetapi.models.IncomeType
import com.example.internetapi.models.TransferMoneyRequest
import com.example.internetapi.models.UpdateAccountRequest
import com.example.internetapi.models.UpdateAccountResponse
import com.example.internetapi.repository.AccountRepository
import com.example.internetapi.ui.viewModel.AccountViewModel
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
import java.time.LocalDate

/** Runs the start screen on a fake API helper, so no server is contacted. */
@RunWith(AndroidJUnit4::class)
class MainScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val accounts = MainAccounts()
    private val owner = MainLifecycle()
    private val started = mutableListOf<String>()

    @Volatile
    private var menuEnabled = true

    @Before
    fun resetMonth() {
        MonthSelector.month = 0
    }

    @After
    fun restoreMonth() {
        MonthSelector.month = 0
    }

    @Test
    fun menu_hasTilesInTwoColumnsAndNoHeading() {
        show()

        composeRule.onNodeWithText("Menu").assertDoesNotExist()
        val tiles = ENTRIES.map {
            composeRule.onNodeWithText(it).performScrollTo().assertHasClickAction()
            it
        }.map { composeRule.onNodeWithText(it).getUnclippedBoundsInRoot() }
        // Bounds are compared in pairs, which stay together however far the screen is scrolled.
        ENTRIES.chunked(2).filter { it.size == 2 }.forEach { (first, second) ->
            composeRule.onNodeWithText(first).performScrollTo()
            val left = composeRule.onNodeWithText(first).getUnclippedBoundsInRoot()
            val right = composeRule.onNodeWithText(second).getUnclippedBoundsInRoot()
            assertEquals("$first and $second share a row", left.top, right.top)
            assertTrue("$first is left of $second", left.right <= right.left)
        }
        assertEquals("Left column", 1, tiles.filterIndexed { i, _ -> i % 2 == 0 }.map { it.left }.distinct().size)
        assertEquals("Right column", 1, tiles.filterIndexed { i, _ -> i % 2 == 1 }.map { it.left }.distinct().size)
    }

    @Test
    fun topBar_hasTheTitleAndTheSettingsIconAboveTheContent() {
        show()

        val title = composeRule.onNodeWithText(TITLE).assertIsDisplayed().getUnclippedBoundsInRoot()
        val settings = composeRule.onNodeWithContentDescription(SETTINGS)
            .assertIsDisplayed().assertHasClickAction().getUnclippedBoundsInRoot()
        val summary = composeRule.onNodeWithText("Saldo kont").getUnclippedBoundsInRoot()
        assertTrue("Title above the summary", title.bottom <= summary.top)
        assertTrue("Settings above the summary", settings.bottom <= summary.top)
        assertTrue("Settings right of the title", title.right <= settings.left)
        // The former button at the bottom had the text.
        composeRule.onNodeWithText(SETTINGS).assertDoesNotExist()
    }

    @Test
    fun tiles_openTheirScreens() {
        show()

        ENTRIES.forEach {
            composeRule.onNodeWithText(it).performScrollTo().assertIsEnabled().performClick()
        }
        composeRule.onNodeWithContentDescription(SETTINGS).assertIsEnabled().performClick()

        assertEquals(
            listOf(
                AccountActivity::class.java, DepositActivity::class.java, BondActivity::class.java,
                BudgetActivity::class.java, ChartActivity::class.java, MediaActivity::class.java,
                CategoryActivity::class.java, SettingsActivity::class.java
            ).map { it.name },
            started
        )
    }

    @Test
    fun summary_showsBalanceAndExpensesOfAllAccountsAfterOneCall() {
        show()

        waitForText(money("1200.75"))
        composeRule.onNodeWithText("Saldo kont").assertIsDisplayed()
        composeRule.onNodeWithText(expenseTitle(0)).assertIsDisplayed()
        composeRule.onNodeWithText(money("80.55")).assertIsDisplayed()
        composeRule.waitForIdle()
        assertEquals(1, accounts.loads)
    }

    @Test
    fun screenResumedAfterItIsShown_loadsOnce() {
        show(resumed = false)
        composeRule.waitForIdle()

        move(Lifecycle.State.RESUMED)

        waitForText(money("1200.75"))
        composeRule.waitForIdle()
        assertEquals(1, accounts.loads)
    }

    @Test
    fun eachResume_reloadsOnce() {
        show()
        waitForText(money("1200.75"))

        accounts.items = listOf(account(1, "10.00", "3.00"))
        pauseAndResume()

        waitForText(money("10.00"))
        composeRule.onNodeWithText(money("3.00")).assertIsDisplayed()
        composeRule.waitForIdle()
        assertEquals(2, accounts.loads)

        pauseAndResume()
        composeRule.waitUntil(TIMEOUT) { accounts.loads >= 3 }
        composeRule.waitForIdle()
        assertEquals(3, accounts.loads)
    }

    @Test
    fun whileLoading_dashesAreShownAndTheMenuWorks() {
        val gate = CompletableDeferred<Unit>().also { accounts.gate = it }
        show()
        composeRule.waitUntil(TIMEOUT) { accounts.loads == 1 }

        assertDashes()
        composeRule.onNodeWithText("Konta").performClick()
        assertEquals(listOf(AccountActivity::class.java.name), started)

        gate.complete(Unit)
        waitForText(money("1200.75"))
        composeRule.onNodeWithText("—").assertDoesNotExist()
    }

    @Test
    fun failedFirstLoad_keepsDashesAndTheMenu() {
        accounts.failure = true
        show()
        composeRule.waitUntil(TIMEOUT) { accounts.loads == 1 }
        composeRule.waitForIdle()

        assertDashes()
        composeRule.onNodeWithText("Konta").assertIsEnabled().performClick()
        assertEquals(listOf(AccountActivity::class.java.name), started)
        assertEquals(1, accounts.loads)
    }

    @Test
    fun failedReload_keepsTheLoadedValues() {
        show()
        waitForText(money("1200.75"))

        val gate = CompletableDeferred<Unit>().also { accounts.gate = it }
        accounts.failure = true
        pauseAndResume()
        composeRule.waitUntil(TIMEOUT) { accounts.loads == 2 }
        composeRule.waitForIdle()
        // While loading again.
        composeRule.onNodeWithText(money("1200.75")).assertIsDisplayed()
        composeRule.onNodeWithText(money("80.55")).assertIsDisplayed()

        gate.complete(Unit)
        composeRule.waitForIdle()
        Thread.sleep(300)
        composeRule.onNodeWithText(money("1200.75")).assertIsDisplayed()
        composeRule.onNodeWithText(money("80.55")).assertIsDisplayed()
        composeRule.onNodeWithText("—").assertDoesNotExist()
    }

    @Test
    fun expenseTitle_followsTheSelectedMonthAfterResume() {
        MonthSelector.month = -1
        show()
        waitForText(expenseTitle(-1))

        MonthSelector.month = -12
        pauseAndResume()

        waitForText(expenseTitle(-12))
        composeRule.onNodeWithText(expenseTitle(-1)).assertDoesNotExist()
    }

    @Test
    fun hiddenMenu_loadsNothingAndShowsNoSummary() {
        menuEnabled = false
        show()
        pauseAndResume()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Saldo kont").assertDoesNotExist()
        composeRule.onNodeWithText("Konta").assertDoesNotExist()
        composeRule.onNodeWithText(TITLE).assertIsDisplayed()
        composeRule.onNodeWithText("Menu").assertDoesNotExist()
        composeRule.onNodeWithText(SETTINGS).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(SETTINGS).assertIsDisplayed().performClick()
        assertEquals(listOf(SettingsActivity::class.java.name), started)
        assertEquals(0, accounts.loads)
    }

    @Test
    fun menuShownOnReturnFromSettings_loadsOnce() {
        menuEnabled = false
        show()
        composeRule.waitForIdle()

        menuEnabled = true
        pauseAndResume()

        waitForText(money("1200.75"))
        composeRule.waitForIdle()
        assertEquals(1, accounts.loads)
    }

    private fun show(resumed: Boolean = true) {
        if (resumed) move(Lifecycle.State.RESUMED)
        val viewModel = AccountViewModel(AccountRepository(accounts))
        val recording = object : ContextWrapper(ApplicationProvider.getApplicationContext<Context>()) {
            override fun startActivity(intent: Intent) {
                started += intent.component!!.className
            }
        }
        val shouldLoadMenu = { menuEnabled }
        composeRule.setContent {
            CompositionLocalProvider(LocalContext provides recording, LocalLifecycleOwner provides owner) {
                MaterialTheme { MainScreen(shouldLoadMenu = shouldLoadMenu, accountViewModel = viewModel) }
            }
        }
    }

    private fun move(state: Lifecycle.State) {
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().runOnMainSync { owner.move(state) }
    }

    private fun pauseAndResume() {
        composeRule.waitForIdle()
        move(Lifecycle.State.STARTED)
        composeRule.waitForIdle()
        move(Lifecycle.State.RESUMED)
    }

    private fun assertDashes() {
        composeRule.onNodeWithText("Saldo kont").assertIsDisplayed()
        composeRule.onNodeWithText(expenseTitle(0)).assertIsDisplayed()
        assertEquals(2, composeRule.onAllNodesWithText("—").fetchSemanticsNodes().size)
    }

    private fun waitForText(value: String) {
        composeRule.waitUntil(TIMEOUT) { composeRule.onAllNodesWithText(value).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun money(value: String) = formatMoney(BigDecimal(value))

    private fun expenseTitle(monthOffset: Int): String {
        val months = listOf(
            "Styczeń", "Luty", "Marzec", "Kwiecień", "Maj", "Czerwiec",
            "Lipiec", "Sierpień", "Wrzesień", "Październik", "Listopad", "Grudzień"
        )
        val date = LocalDate.now().withDayOfMonth(1).plusMonths(monthOffset.toLong())
        return "Wydatki – ${months[date.monthValue - 1]} ${date.year}"
    }

    private companion object {
        const val TIMEOUT = 5_000L
        const val TITLE = "Finanse"
        const val SETTINGS = "Ustawienia"
        val ENTRIES = listOf("Konta", "Lokaty", "Obligacje", "Budżet", "Wykresy", "Media", "Zarządzanie")
    }
}

private fun account(id: Int, money: String, expense: String) =
    Account(id, "Konto $id", BigDecimal(money), BigDecimal(expense), BigDecimal("999.99"))

private class MainLifecycle : LifecycleOwner {
    private val registry = LifecycleRegistry(this)

    override val lifecycle: Lifecycle get() = registry

    /** Main thread only. */
    fun move(state: Lifecycle.State) {
        registry.currentState = state
    }
}

private class MainAccounts : AccountApiHelper {
    @Volatile var loads = 0
    @Volatile var failure = false

    /** Holds the loads until completed. */
    @Volatile var gate: CompletableDeferred<Unit>? = null
    @Volatile var items = listOf(account(1, "1000.25", "50.05"), account(2, "200.50", "30.50"))

    override suspend fun getAccounts(): Response<List<Account>> {
        loads += 1
        gate?.await()
        return if (failure) {
            Response.error(500, ResponseBody.create(null, """{"code":"INTERNAL_ERROR","message":"Down"}"""))
        } else {
            Response.success(items)
        }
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

    private fun unused(): Nothing = error("Not used by the start screen")
}
