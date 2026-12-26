package com.example.internetapi.ui

import android.content.Context
import android.view.View
import android.widget.DatePicker
import androidx.compose.material.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.internetapi.R
import com.example.internetapi.api.AccountApiHelper
import com.example.internetapi.api.BondApiHelper
import com.example.internetapi.config.MoneyFormatter
import com.example.internetapi.models.Account
import com.example.internetapi.models.AccountIncome
import com.example.internetapi.models.AccountIncomeRequest
import com.example.internetapi.models.AccountInvoice
import com.example.internetapi.models.AccountOperation
import com.example.internetapi.models.BondDetails
import com.example.internetapi.models.BondPeriod
import com.example.internetapi.models.BondType
import com.example.internetapi.models.CreateBondRequest
import com.example.internetapi.models.IncomeType
import com.example.internetapi.models.TransferMoneyRequest
import com.example.internetapi.models.UpdateAccountRequest
import com.example.internetapi.models.UpdateAccountResponse
import com.example.internetapi.repository.AccountRepository
import com.example.internetapi.repository.BondRepository
import com.example.internetapi.ui.viewModel.AccountViewModel
import com.example.internetapi.ui.viewModel.BondViewModel
import kotlinx.coroutines.CompletableDeferred
import okhttp3.ResponseBody
import org.hamcrest.Matcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.Response
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.CopyOnWriteArrayList

/** Runs the screen on fake API helpers, so no server is contacted. */
@RunWith(AndroidJUnit4::class)
class BondScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val today: LocalDate = LocalDate.now()
    private val bonds = FakeBonds()
    private val accounts = FakeBondAccounts()

    // List

    @Test
    fun card_showsAllValuesNextToTheirLabels() {
        val purchase = today.minusMonths(2)
        val end = today.plusMonths(10)
        bonds.items = listOf(
            bondOf(
                id = 1,
                series = "EDO0136",
                periods = listOf(periodOf(1, purchase, end, "5.7500")),
                quantity = 12,
                price = "99.90",
                margin = "1.5000",
                fee = "3.00"
            )
        )
        openList("EDO0136")
        waitFor(hasText("Main"))

        val texts = cardTexts("EDO0136")
        // The nominal value does not depend on the purchase price.
        val summary = context.getString(R.string.bond_summary, 12, money("1200.00"))
        assertTrue("$summary not in $texts", summary in texts)
        assertRow(texts, R.string.deposit_account, "Main")
        assertRow(texts, R.string.bond_purchase_price, money("99.90"))
        assertRow(texts, R.string.bond_purchase_date, purchase.toString())
        assertRow(texts, R.string.bond_maturity_date, end.toString())
        assertRow(texts, R.string.bond_current_rate, percent("5.75"))
        assertRow(texts, R.string.bond_margin, percent("1.5"))
        assertRow(texts, R.string.bond_fee, money("3.00"))
    }

    @Test
    fun cards_showRateOfCurrentPeriodMissingRateAndMatured() {
        val start = today.minusYears(1)
        val next = today.plusYears(1)
        bonds.items = listOf(
            bondOf(1, "TOS0101", listOf(periodOf(1, start, today, "4.40"), periodOf(2, today, next, "6.15"))),
            bondOf(2, "COI0202", listOf(periodOf(1, start, today, "4.75"), periodOf(2, today, next, null))),
            bondOf(3, "OTS0303", listOf(periodOf(1, today.minusMonths(3), today, "3.00")))
        )
        openList("TOS0101")

        assertRow(cardTexts("TOS0101"), R.string.bond_current_rate, percent("6.15"))
        assertRow(cardTexts("COI0202"), R.string.bond_current_rate, text(R.string.bond_rate_missing))
        assertRow(cardTexts("OTS0303"), R.string.bond_current_rate, text(R.string.bond_matured))
    }

    /** Zero is a value, so its row must stay. */
    @Test
    fun cards_leaveOutOnlyNullMarginAndFee() {
        bonds.items = listOf(
            bondOf(1, "OTS0101", margin = null, fee = null),
            bondOf(2, "TOS0202", margin = null, fee = "1.00"),
            bondOf(3, "ROR0303", margin = "0.0000", fee = "0.00")
        )
        openList("OTS0101")

        val ots = cardTexts("OTS0101")
        assertFalse(text(R.string.bond_margin) in ots)
        assertFalse(text(R.string.bond_fee) in ots)
        val tos = cardTexts("TOS0202")
        assertFalse(text(R.string.bond_margin) in tos)
        assertRow(tos, R.string.bond_fee, money("1.00"))
        val ror = cardTexts("ROR0303")
        assertRow(ror, R.string.bond_margin, percent("0"))
        assertRow(ror, R.string.bond_fee, money("0.00"))
    }

    @Test
    fun card_showsNumberOfUnknownAccount() {
        bonds.items = listOf(bondOf(1, "OTS0101", accountId = 7), bondOf(2, "OTS0202", accountId = 99))
        openList("OTS0101")
        // Accounts are loaded once the known name is visible.
        waitFor(hasText("Savings"))

        assertRow(
            cardTexts("OTS0202"),
            R.string.deposit_account,
            context.getString(R.string.deposit_account_unknown, 99)
        )
    }

    /** The order matches no ascending or descending sort by id, series or maturity date. */
    @Test
    fun list_keepsApiOrder() {
        fun ending(months: Long) = listOf(periodOf(1, today, today.plusMonths(months), "3.00"))
        bonds.items = listOf(
            bondOf(2, "OTS0202", ending(2)),
            bondOf(3, "OTS0303", ending(3)),
            bondOf(1, "OTS0101", ending(1))
        )
        openList("OTS0202")
        waitFor(hasText("OTS0101"))

        val byPosition = listOf("OTS0101", "OTS0202", "OTS0303").sortedBy { topOf(hasText(it)) }
        assertEquals(listOf("OTS0202", "OTS0303", "OTS0101"), byPosition)
    }

    @Test
    fun emptyList_showsEmptyState() {
        openScreen()

        waitFor(hasText(text(R.string.bonds_empty)))
    }

    @Test
    fun bondLoadError_isNotShownAsEmptyList() {
        bonds.loadFailure = bondError("Database is down")
        openScreen()

        waitFor(hasText(context.getString(R.string.error_bond_load, "Database is down")))
        composeRule.onNodeWithText(text(R.string.bonds_empty)).assertDoesNotExist()
    }

    @Test
    fun accountsLoadError_isReportedAndBondsStayVisible() {
        bonds.items = listOf(bondOf(1, "OTS0101"))
        accounts.failure = bondError("Database is down")
        openScreen()

        waitFor(hasText(context.getString(R.string.error_deposit_accounts, "Database is down")))
        waitFor(hasText("OTS0101"))
    }

    @Test
    fun resume_reloadsBondsAndAccountsAndKeepsListWhileRefreshing() {
        bonds.items = listOf(bondOf(1, "OTS0101"))
        val owner = TestLifecycleOwner()
        composeRule.runOnUiThread { owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME) }
        openScreen(owner)
        waitFor(hasText("OTS0101"))
        waitFor(hasText("Main"))
        val bondLoads = bonds.loads
        val accountLoads = accounts.loads

        val gate = CompletableDeferred<Unit>().also { bonds.loadGate = it }
        bonds.items = listOf(bondOf(2, "OTS0202"))
        composeRule.runOnUiThread {
            owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }

        composeRule.waitUntil(TIMEOUT) { bonds.loads > bondLoads && accounts.loads > accountLoads }
        composeRule.onNodeWithText("OTS0101").assertIsDisplayed()
        gate.complete(Unit)
        waitFor(hasText("OTS0202"))
    }

    // Form

    @Test
    fun form_showsMarginAndFeeOnlyForTypesThatUseThem() {
        openForm()
        composeRule.onNode(hasTestTag(BondTestTags.TypeSelector) and hasText(text(R.string.deposit_choose))).assertExists()
        assertTypeFields(margin = false, fee = false)

        // Alternates between the variants, so fields have to appear and disappear.
        selectType("EDO")
        assertTypeFields(margin = true, fee = true)
        selectType("OTS")
        assertTypeFields(margin = false, fee = false)
        selectType("ROR")
        assertTypeFields(margin = true, fee = true)
        selectType("TOS")
        assertTypeFields(margin = false, fee = true)
        listOf("DOR", "COI", "ROS", "ROD").forEach {
            selectType(it)
            assertTypeFields(margin = true, fee = true)
        }
    }

    @Test
    fun accountSelector_listsAccountsByName() {
        openForm()
        composeRule.onNode(hasTestTag(BondTestTags.AccountSelector) and hasText(text(R.string.deposit_choose)))
            .performScrollTo().performClick()

        val main = context.getString(R.string.deposit_account_option, "Main", money("20000.00"))
        val savings = context.getString(R.string.deposit_account_option, "Savings", money("500.00"))
        waitFor(option(main))
        assertTrue(topOf(option(main)) < topOf(option(savings)))

        composeRule.onNode(option(savings)).performClick()
        waitFor(hasTestTag(BondTestTags.AccountSelector) and hasText(savings))
    }

    @Test
    fun purchaseAmount_followsQuantityAndPriceAndIsHiddenWhenEitherIsInvalid() {
        openForm()
        composeRule.onNode(field(R.string.bond_purchase_price) and hasText("100,00")).assertExists()
        assertNoPurchaseAmount()

        type(R.string.bond_quantity, "50")
        assertPurchaseAmount("5000.00")
        type(R.string.bond_purchase_price, "99,90")
        assertPurchaseAmount("4995.00")
        type(R.string.bond_purchase_price, "100,01")
        assertNoPurchaseAmount()

        type(R.string.bond_purchase_price, "99,90")
        assertPurchaseAmount("4995.00")
        type(R.string.bond_quantity, "1,5")
        assertNoPurchaseAmount()
    }

    @Test
    fun save_showsValidationErrorsInFormWithoutSending() {
        openForm()
        save()
        waitFor(inForm(text(R.string.error_deposit_account)))

        selectAccount("Main")
        save()
        waitFor(inForm(text(R.string.error_bond_type)))
        assertEquals(0, bonds.createCalls.size)
    }

    @Test
    fun save_sendsExactRequestWithDefaultPriceDateAndDeduction() {
        openForm()
        composeRule.onNodeWithTag(BondTestTags.Deduct).performScrollTo().assertIsOn()
        composeRule.onNodeWithText(text(R.string.deposit_deduct)).assertExists()
        composeRule.onNodeWithText(text(R.string.bond_deduct_hint)).assertExists()
        fillForm()
        save()

        waitFor(hasText(text(R.string.success_bond_created)))
        assertEquals(listOf(edoRequest), bonds.createCalls.toList())
    }

    @Test
    fun save_ignoresMarginAndFeeLeftFromPreviousType() {
        openForm()
        fillForm()
        type(R.string.bond_margin, "abc")
        type(R.string.bond_fee, "1000")
        closeSoftKeyboard()
        selectType("OTS")
        save()

        waitFor(hasText(text(R.string.success_bond_created)))
        assertEquals(
            listOf(edoRequest.copy(type = BondType.OTS, margin = null, earlyRedemptionFee = null)),
            bonds.createCalls.toList()
        )
    }

    @Test
    fun success_closesFormAndReloadsBondsAndAccounts() {
        openForm()
        composeRule.onNodeWithContentDescription(text(R.string.bond_add)).assertDoesNotExist()
        fillForm()
        val bondLoads = bonds.loads
        val accountLoads = accounts.loads
        save()

        waitFor(hasText(text(R.string.success_bond_created)))
        composeRule.onNodeWithTag(BondTestTags.Form).assertDoesNotExist()
        waitFor(hasText(CREATED_SERIES))
        composeRule.waitUntil(TIMEOUT) { bonds.loads > bondLoads && accounts.loads > accountLoads }
    }

    /** All fields differ from their defaults, so a lost value changes the second request. */
    @Test
    fun apiError_isShownInFormReloadsListsAndKeepsAllValuesForRetry() {
        bonds.createFailure = bondError("Account does not exist or has insufficient funds")
        val purchaseDate = today.minusDays(40)
        openForm()
        fillForm()
        type(R.string.bond_purchase_price, "99,90")
        closeSoftKeyboard()
        val latestSelectable = pickPurchaseDate(purchaseDate)
        assertEquals(today, latestSelectable)
        composeRule.onNodeWithTag(BondTestTags.Deduct).performScrollTo().performClick()
        val bondLoads = bonds.loads
        val accountLoads = accounts.loads
        save()

        waitFor(
            inForm(
                context.getString(R.string.error_bond_create, "Account does not exist or has insufficient funds")
            )
        )
        composeRule.waitUntil(TIMEOUT) { bonds.loads > bondLoads && accounts.loads > accountLoads }

        bonds.createFailure = null
        save()
        waitFor(hasText(text(R.string.success_bond_created)))
        val expected = edoRequest.copy(
            purchasePrice = BigDecimal("99.90"),
            purchaseDate = purchaseDate.toString(),
            deductFromAccount = false
        )
        assertEquals(listOf(expected, expected), bonds.createCalls.toList())
    }

    @Test
    fun pendingRequest_disablesFormAndIgnoresSystemBack() {
        val gate = CompletableDeferred<Unit>().also { bonds.createGate = it }
        openForm()
        fillForm()
        save()
        composeRule.waitUntil(TIMEOUT) { bonds.createCalls.isNotEmpty() }

        listOf(
            hasTestTag(BondTestTags.AccountSelector),
            hasTestTag(BondTestTags.TypeSelector),
            hasTestTag(BondTestTags.Deduct),
            field(R.string.bond_quantity),
            field(R.string.bond_purchase_price),
            field(R.string.bond_first_rate),
            field(R.string.bond_margin),
            field(R.string.bond_fee),
            inForm(text(R.string.deposit_today)),
            inForm(text(R.string.cancel)),
            inForm(text(R.string.save))
        ).forEach { composeRule.onNode(it).assertIsNotEnabled() }
        pressBack()
        composeRule.onNodeWithTag(BondTestTags.Form).assertExists()

        gate.complete(Unit)
        waitFor(hasText(text(R.string.success_bond_created)))
        assertEquals(1, bonds.createCalls.size)
    }

    @Test
    fun save_isSentOnceForTwoTapsBeforeRecomposition() {
        val gate = CompletableDeferred<Unit>().also { bonds.createGate = it }
        openForm()
        fillForm()
        composeRule.onNode(inForm(text(R.string.save))).performScrollTo().clickTwiceBeforeRecomposition()

        composeRule.waitUntil(TIMEOUT) { bonds.createCalls.isNotEmpty() }
        gate.complete(Unit)
        waitFor(hasText(text(R.string.success_bond_created)))
        assertEquals(1, bonds.createCalls.size)
    }

    @Test
    fun cancel_closesFilledFormWithoutSending() {
        openForm()
        fillForm()
        composeRule.onNode(inForm(text(R.string.cancel))).performScrollTo().performClick()

        assertFormClosedWithoutSending()
    }

    @Test
    fun systemBack_closesForm() {
        openForm()
        pressBack()

        assertFormClosedWithoutSending()
    }

    private fun assertFormClosedWithoutSending() {
        waitFor(hasText(text(R.string.bonds_empty)))
        composeRule.onNodeWithTag(BondTestTags.Form).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(text(R.string.bond_add)).assertIsDisplayed()
        assertEquals(0, bonds.createCalls.size)
    }

    private fun assertPurchaseAmount(amount: String) {
        waitFor(inForm(money(amount)))
        composeRule.onNode(inForm(text(R.string.bond_purchase_amount))).assertExists()
    }

    private fun assertNoPurchaseAmount() {
        composeRule.onNode(inForm(text(R.string.bond_purchase_amount))).assertDoesNotExist()
    }

    private fun openScreen(owner: LifecycleOwner? = null) {
        val bondViewModel = BondViewModel(BondRepository(bonds))
        val accountViewModel = AccountViewModel(AccountRepository(accounts))
        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides (owner ?: LocalLifecycleOwner.current)) {
                MaterialTheme { BondScreen(bondViewModel, accountViewModel) }
            }
        }
    }

    private fun openList(firstSeries: String) {
        openScreen()
        waitFor(hasText(firstSeries))
    }

    private fun openForm() {
        openScreen()
        waitFor(hasText(text(R.string.bonds_empty)))
        composeRule.onNodeWithContentDescription(text(R.string.bond_add)).performClick()
        waitFor(hasTestTag(BondTestTags.Form))
    }

    /** Enters the values of [edoRequest], leaving the price, date and deduction at their defaults. */
    private fun fillForm() {
        selectAccount("Savings")
        selectType("EDO")
        type(R.string.bond_quantity, "3")
        type(R.string.bond_first_rate, "5,75")
        type(R.string.bond_margin, "1,50")
        type(R.string.bond_fee, "2,00")
        closeSoftKeyboard()
    }

    private fun selectAccount(name: String) {
        composeRule.onNodeWithTag(BondTestTags.AccountSelector).performScrollTo().performClick()
        composeRule.onNode(hasText("$name (", substring = true) and hasAnyAncestor(isPopup())).performClick()
    }

    private fun selectType(name: String) {
        composeRule.onNodeWithTag(BondTestTags.TypeSelector).performScrollTo().performClick()
        composeRule.onNode(option(name)).performScrollTo().performClick()
        waitFor(hasTestTag(BondTestTags.TypeSelector) and hasText(name))
    }

    /** Returns the latest date the picker allows. */
    private fun pickPurchaseDate(date: LocalDate): LocalDate {
        composeRule.onNode(inForm(text(R.string.deposit_today)) and hasClickAction()).performScrollTo().performClick()
        var maxDate = 0L
        onView(isAssignableFrom(DatePicker::class.java)).perform(object : ViewAction {
            override fun getConstraints(): Matcher<View> = isAssignableFrom(DatePicker::class.java)
            override fun getDescription(): String = "pick $date"
            override fun perform(uiController: UiController, view: View) {
                val picker = view as DatePicker
                maxDate = picker.maxDate
                picker.updateDate(date.year, date.monthValue - 1, date.dayOfMonth)
                uiController.loopMainThreadUntilIdle()
            }
        })
        onView(withId(android.R.id.button1)).perform(click())
        return Instant.ofEpochMilli(maxDate).atZone(ZoneId.systemDefault()).toLocalDate()
    }

    private fun save() {
        composeRule.onNode(inForm(text(R.string.save))).performScrollTo().performClick()
    }

    private fun type(label: Int, value: String) {
        composeRule.onNode(field(label)).performScrollTo().performTextReplacement(value)
    }

    private fun assertTypeFields(margin: Boolean, fee: Boolean) {
        composeRule.onNode(field(R.string.bond_quantity)).assertExists()
        composeRule.onNode(field(R.string.bond_first_rate)).assertExists()
        assertPresence(R.string.bond_margin, margin)
        assertPresence(R.string.bond_fee, fee)
    }

    private fun assertPresence(label: Int, expected: Boolean) {
        val node = composeRule.onNode(field(label))
        if (expected) node.assertExists() else node.assertDoesNotExist()
    }

    private fun field(label: Int): SemanticsMatcher = hasSetTextAction() and inForm(text(label))

    private fun inForm(value: String): SemanticsMatcher =
        hasText(value) and hasAnyAncestor(hasTestTag(BondTestTags.Form))

    private fun option(value: String): SemanticsMatcher = hasText(value) and hasAnyAncestor(isPopup())

    /** Two taps handled in one frame, before the button can be redrawn as disabled. */
    private fun SemanticsNodeInteraction.clickTwiceBeforeRecomposition() {
        val onClick = fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        composeRule.runOnUiThread {
            onClick()
            onClick()
        }
    }

    /** All texts of one card in display order. Each Card is a semantics node of its own. */
    private fun cardTexts(series: String): List<String> {
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(series))
        return textsOf(composeRule.onNodeWithText(series).fetchSemanticsNode().parent!!)
    }

    private fun textsOf(node: SemanticsNode): List<String> =
        node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
            node.children.flatMap { textsOf(it) }

    private fun assertRow(cardTexts: List<String>, label: Int, value: String) {
        val index = cardTexts.indexOf(text(label))
        assertTrue("${text(label)} not in $cardTexts", index >= 0)
        assertEquals(text(label), value, cardTexts.getOrNull(index + 1))
    }

    private fun topOf(matcher: SemanticsMatcher): Float =
        composeRule.onNode(matcher).fetchSemanticsNode().boundsInRoot.top

    private fun waitFor(matcher: SemanticsMatcher) {
        composeRule.waitUntil(TIMEOUT) { composeRule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun text(id: Int) = context.getString(id)

    private fun money(value: String) = MoneyFormatter.df.format(BigDecimal(value))

    private fun percent(value: String) = context.getString(R.string.bond_percent, formatPercent(BigDecimal(value)))

    private companion object {
        const val TIMEOUT = 5_000L
    }
}

private const val CREATED_SERIES = "NEW0136"

private val edoRequest = CreateBondRequest(
    accountId = 7,
    type = BondType.EDO,
    quantity = 3,
    purchasePrice = BigDecimal("100.00"),
    firstPeriodRate = BigDecimal("5.75"),
    margin = BigDecimal("1.50"),
    earlyRedemptionFee = BigDecimal("2.00"),
    purchaseDate = null,
    deductFromAccount = true
)

private fun periodOf(number: Int, start: LocalDate, end: LocalDate, rate: String?) =
    BondPeriod(number, start.toString(), end.toString(), rate?.let { BigDecimal(it) })

private fun bondOf(
    id: Long,
    series: String,
    periods: List<BondPeriod> = listOf(
        periodOf(1, LocalDate.now().minusMonths(1), LocalDate.now().plusMonths(2), "3.00")
    ),
    accountId: Int = 2,
    quantity: Int = 3,
    price: String = "100.00",
    margin: String? = null,
    fee: String? = null
) = BondDetails(
    id = id,
    accountId = accountId,
    type = series.take(3),
    series = series,
    quantity = quantity,
    nominalValue = BigDecimal(quantity * 100),
    purchasePrice = BigDecimal(price),
    purchaseDate = periods.first().startDate,
    maturityDate = periods.last().endDate,
    recordedDate = LocalDate.now().toString(),
    margin = margin?.let { BigDecimal(it) },
    earlyRedemptionFee = fee?.let { BigDecimal(it) },
    periods = periods
)

private fun bondError(message: String) = """{"code":"BAD_REQUEST","message":"$message"}"""

private fun <T> failedResponse(body: String): Response<T> = Response.error(400, ResponseBody.create(null, body))

private class TestLifecycleOwner : LifecycleOwner {
    val registry = LifecycleRegistry(this)

    override fun getLifecycle(): Lifecycle = registry
}

private class FakeBonds : BondApiHelper {
    val createCalls = CopyOnWriteArrayList<CreateBondRequest>()

    @Volatile var items = emptyList<BondDetails>()
    @Volatile var loads = 0
    @Volatile var loadFailure: String? = null
    @Volatile var createFailure: String? = null

    /** Hold the requests until completed. */
    @Volatile var loadGate: CompletableDeferred<Unit>? = null
    @Volatile var createGate: CompletableDeferred<Unit>? = null

    override suspend fun getBonds(): Response<List<BondDetails>> {
        loads += 1
        loadGate?.await()
        return loadFailure?.let { failedResponse(it) } ?: Response.success(items)
    }

    override suspend fun createBond(request: CreateBondRequest): Response<BondDetails> {
        createCalls += request
        createGate?.await()
        createFailure?.let { return failedResponse(it) }
        val bond = bondOf(50, CREATED_SERIES, accountId = request.accountId, quantity = request.quantity)
        items = items + bond
        return Response.success(bond)
    }
}

private class FakeBondAccounts : AccountApiHelper {
    @Volatile var loads = 0
    @Volatile var failure: String? = null

    /** Not in name order, because the form has to sort them. */
    override suspend fun getAccounts(): Response<List<Account>> {
        loads += 1
        failure?.let { return failedResponse(it) }
        return Response.success(
            listOf(
                Account(7, "Savings", BigDecimal("500.00"), BigDecimal.ZERO, BigDecimal.ZERO),
                Account(2, "Main", BigDecimal("20000.00"), BigDecimal.ZERO, BigDecimal.ZERO)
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

    private fun unused(): Nothing = error("Not used by the bonds screen")
}
