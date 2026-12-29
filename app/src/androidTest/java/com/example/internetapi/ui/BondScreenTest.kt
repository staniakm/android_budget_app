package com.example.internetapi.ui

import android.content.Context
import android.view.View
import android.widget.DatePicker
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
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
import com.example.internetapi.config.formatMoney
import com.example.internetapi.models.Account
import com.example.internetapi.models.AccountIncome
import com.example.internetapi.models.AccountIncomeRequest
import com.example.internetapi.models.AccountInvoice
import com.example.internetapi.models.AccountOperation
import com.example.internetapi.models.BondDetails
import com.example.internetapi.models.BondPeriod
import com.example.internetapi.models.BondRate
import com.example.internetapi.models.BondRedemption
import com.example.internetapi.models.BondSettlement
import com.example.internetapi.models.BondType
import com.example.internetapi.models.BondValuation
import com.example.internetapi.models.ClosedBond
import com.example.internetapi.models.CreateBondRequest
import com.example.internetapi.models.IncomeType
import com.example.internetapi.models.RedeemBondRequest
import com.example.internetapi.models.TransferMoneyRequest
import com.example.internetapi.models.UpdateAccountRequest
import com.example.internetapi.models.UpdateAccountResponse
import com.example.internetapi.models.UpdateBondRatesRequest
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
import java.net.SocketTimeoutException
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Collections
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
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
        expand("EDO0136")
        waitFor(hasText("Main"))

        val texts = cardTexts("EDO0136")
        // The nominal value does not depend on the purchase price.
        val summary = context.getString(R.string.bond_summary, 12, money("1200.00"))
        assertTrue("$summary not in $texts", summary in texts)
        assertRow(texts, R.string.deposit_account, "Main")
        assertRow(texts, R.string.bond_purchase_price, money("99.90"))
        assertRow(texts, R.string.bond_purchase_date, polishDate(purchase))
        assertRow(texts, R.string.bond_maturity_date, polishDate(end))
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
        expand("OTS0101")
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

        // The cards do not fit on one screen, so the titles are collected while scrolling down.
        val inOrder = mutableListOf<String>()
        bonds.items.indices.forEach { index ->
            composeRule.onNode(hasScrollToNodeAction()).performScrollToIndex(index)
            inOrder += titlesFromTop("OTS0101", "OTS0202", "OTS0303").filterNot { it in inOrder }
        }
        assertEquals(listOf("OTS0202", "OTS0303", "OTS0101"), inOrder.toList())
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

        waitForDisplayed(hasText(context.getString(R.string.error_bond_load, "Database is down")))
        composeRule.onNodeWithText(text(R.string.bonds_empty)).assertDoesNotExist()
    }

    @Test
    fun bondLoadError_staysWithRetryUntilALoadSucceeds() {
        val message = context.getString(R.string.error_bond_load, "Database is down")
        bonds.loadFailure = bondError("Database is down")
        openScreen()
        composeRule.awaitLoadError(message)
        composeRule.onNodeWithText(text(R.string.bonds_empty)).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(text(R.string.bond_add)).assertIsDisplayed()

        val gate = CompletableDeferred<Unit>().also { bonds.loadGate = it }
        bonds.loadFailure = null
        bonds.items = listOf(bondOf(1, "OTS0101"))
        composeRule.retry { bonds.loads }
        composeRule.assertNoLoadError(message)

        gate.complete(Unit)
        waitFor(hasText("OTS0101"))
        composeRule.assertNoLoadError(message)
    }

    @Test
    fun accountsLoadError_isReportedAndBondsStayVisible() {
        bonds.items = listOf(bondOf(1, "OTS0101"))
        accounts.failure = bondError("Database is down")
        openScreen()

        waitForDisplayed(hasText(context.getString(R.string.error_deposit_accounts, "Database is down")))
        waitFor(hasText("OTS0101"))
    }

    @Test
    fun resume_reloadsBondsAndAccountsAndKeepsListWhileRefreshing() {
        bonds.items = listOf(bondOf(1, "OTS0101"))
        val owner = resumedOwner()
        openScreen(owner)
        waitFor(hasText("OTS0101"))
        expand("OTS0101")
        waitFor(hasText("Main"))
        val bondLoads = bonds.loads
        val accountLoads = accounts.loads

        val gate = CompletableDeferred<Unit>().also { bonds.loadGate = it }
        bonds.items = listOf(bondOf(2, "OTS0202"))
        resumeAgain(owner)

        composeRule.waitUntil(TIMEOUT) { bonds.loads > bondLoads && accounts.loads > accountLoads }
        composeRule.onNodeWithText("OTS0101").assertIsDisplayed()
        gate.complete(Unit)
        waitFor(hasText("OTS0202"))
    }

    @Test
    fun failedRefresh_keepsLoadedList() {
        bonds.items = listOf(bondOf(1, "OTS0101"))
        val owner = resumedOwner()
        openScreen(owner)
        waitFor(hasText("OTS0101"))

        bonds.loadFailure = bondError("Database is down")
        resumeAgain(owner)

        waitForDisplayed(hasText(context.getString(R.string.error_bond_load, "Database is down")))
        composeRule.onNodeWithText("OTS0101").assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.bonds_empty)).assertDoesNotExist()
    }

    @Test
    fun card_keepsLabelReadableNextToLongAccountNameOnNarrowScreenWithLargeFonts() {
        val name = "Konto oszczędnościowe na obligacje skarbowe"
        accounts.mainName = name
        bonds.items = listOf(bondOf(1, "OTS0101"))
        val screen = screenContent(fontScale = 2f)
        composeRule.setContent { Box(Modifier.requiredWidth(360.dp)) { screen() } }
        waitFor(hasText("OTS0101"))
        expand("OTS0101")
        waitFor(hasText(name))

        composeRule.onNodeWithText(name).performScrollTo().assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(text(R.string.deposit_account))
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val label = layouts.single()
        assertEquals("Lines of the label, ${label.size.width} px wide", 1, label.lineCount)
        assertFalse("Label is cut off at ${label.size.width} px", label.hasVisualOverflow)
    }

    @Test
    fun addButton_isAnIcon() {
        openScreen()
        waitFor(hasText(text(R.string.bonds_empty)))

        composeRule.onNodeWithContentDescription("Dodaj").assertIsDisplayed()
        composeRule.onNodeWithText("+", useUnmergedTree = true).assertDoesNotExist()
    }

    // Collapsed cards

    @Test
    fun activeCard_isCollapsedByDefault() {
        val bond = rorBond().copy(margin = BigDecimal("1.50"), earlyRedemptionFee = BigDecimal("2.00"))
        bonds.items = listOf(bond)
        openList(ROR_SERIES)
        composeRule.waitForIdle()

        val texts = collapsedTexts(ROR_SERIES)
        val summary = context.getString(R.string.bond_summary, 3, money("300.00"))
        assertTrue("$summary not in $texts", summary in texts)
        assertRow(texts, R.string.bond_maturity_date, day(bond.maturityDate))
        assertRow(texts, R.string.bond_current_value, money("304.00"))
        assertTrue("$texts", SHOW_DETAILS in texts)
        assertFalse("$texts", HIDE_DETAILS in texts)
        assertAbsent(texts, *detailLabels)
    }

    @Test
    fun activeCard_showsAllRowsAndActionsOnlyWhileExpanded() {
        val bond = rorBond().copy(margin = BigDecimal("1.50"), earlyRedemptionFee = BigDecimal("2.00"))
        bonds.items = listOf(bond)
        openList(ROR_SERIES)

        toggleDetails(ROR_SERIES, SHOW_DETAILS)
        val expanded = collapsedTexts(ROR_SERIES)
        detailLabels.forEach { assertTrue("${text(it)} not in $expanded", text(it) in expanded) }
        assertFalse("$expanded", SHOW_DETAILS in expanded)

        toggleDetails(ROR_SERIES, HIDE_DETAILS)
        val collapsed = collapsedTexts(ROR_SERIES)
        assertAbsent(collapsed, *detailLabels)
        assertTrue("$collapsed", SHOW_DETAILS in collapsed)
    }

    @Test
    fun collapsedCard_keepsWarningsAndHints() {
        val missing = bondOf(1, "OTS0101").copy(missingRates = listOf(2, 3))
        val estimated = bondOf(2, "OTS0202", valuation = valuationOf(estimated = true))
        bonds.items = listOf(missing, estimated, maturedBond().copy(id = 3, series = "OTS0303"))
        openList("OTS0101")

        val message = context.getString(R.string.bond_missing_rates, "2, 3")
        assertTrue(message in collapsedTexts("OTS0101"))
        val estimatedTexts = collapsedTexts("OTS0202")
        assertRow(estimatedTexts, R.string.bond_current_value_estimated, money("304.00"))
        assertTrue(text(R.string.bond_estimated_hint) in estimatedTexts)
        val matured = collapsedTexts("OTS0303")
        assertTrue("$matured", text(R.string.bond_matured) in matured)
        assertTrue("$matured", SHOW_DETAILS in matured)
    }

    @Test
    fun expandedCard_isPerCardAndSurvivesRecreationAndReload() {
        bonds.items = listOf(bondOf(1, "OTS0101"), bondOf(2, "OTS0202"))
        val owner = resumedOwner()
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent(screenContent(owner))
        waitFor(hasText("OTS0101"))
        toggleDetails("OTS0101", SHOW_DETAILS)
        assertTrue(SHOW_DETAILS in collapsedTexts("OTS0202"))

        restorationTester.emulateSavedInstanceStateRestore()
        waitFor(hasText("OTS0101"))
        assertTrue(HIDE_DETAILS in collapsedTexts("OTS0101"))
        assertTrue(SHOW_DETAILS in collapsedTexts("OTS0202"))

        bonds.items = listOf(bondOf(1, "OTS0101", quantity = 5), bondOf(2, "OTS0202"))
        resumeAgain(owner)
        waitFor(hasText(context.getString(R.string.bond_summary, 5, money("500.00"))))
        assertTrue(HIDE_DETAILS in collapsedTexts("OTS0101"))
        assertTrue(SHOW_DETAILS in collapsedTexts("OTS0202"))
    }

    @Test
    fun closedCard_hasNoDetailsButton() {
        bonds.closedItems = listOf(closedRor(price = "100.00"))
        openClosed(CLOSED_SERIES)

        val texts = collapsedTexts(CLOSED_SERIES)
        assertTrue(text(R.string.bond_redeemed_on) in texts)
        assertFalse(SHOW_DETAILS in texts)
        assertFalse(HIDE_DETAILS in texts)
    }

    // Valuation

    @Test
    fun valuation_showsExactValueAndRedemptionAmounts() {
        bonds.items = listOf(
            bondOf(
                1, "EDO0101", quantity = 50, price = "99.90", margin = "1.50", fee = "2.00",
                valuation = valuationOf(
                    accrued = "768.50",
                    current = "5768.50",
                    redemption = redemptionOf("100.00", "673.50", "127.97", "545.53", "5540.53")
                )
            )
        )
        openList("EDO0101")

        val texts = cardTexts("EDO0101")
        assertRow(texts, R.string.bond_current_value, money("5768.50"))
        assertRow(texts, R.string.bond_accrued, money("768.50"))
        assertRedemption(texts, "100.00", "673.50", "127.97", "545.53", "5540.53")
        assertAbsent(
            texts,
            R.string.bond_current_value_estimated,
            R.string.bond_estimated_hint,
            R.string.bond_redemption_unavailable
        )
    }

    @Test
    fun valuation_marksEstimateAndShowsNegativeProfit() {
        bonds.items = listOf(
            bondOf(
                1, "ROR0101", quantity = 100, margin = "0.00", fee = "0.50",
                valuation = valuationOf(
                    accrued = "12.00",
                    current = "10012.00",
                    estimated = true,
                    redemption = redemptionOf("50.00", "-38.00", "0.00", "-38.00", "9962.00")
                )
            )
        )
        openList("ROR0101")

        val texts = cardTexts("ROR0101")
        assertRow(texts, R.string.bond_current_value_estimated, money("10012.00"))
        assertTrue(text(R.string.bond_estimated_hint) in texts)
        assertAbsent(texts, R.string.bond_current_value)
        assertRedemption(texts, "50.00", "-38.00", "0.00", "-38.00", "9962.00")
    }

    @Test
    fun valuation_keepsAmountsWhenRedemptionIsUnavailableToday() {
        bonds.items = listOf(
            bondOf(
                1, "TOS0101", fee = "1.00",
                valuation = valuationOf(
                    redemption = redemptionOf("3.00", "17.70", "3.37", "14.33", "314.33", available = false)
                )
            )
        )
        openList("TOS0101")

        val texts = cardTexts("TOS0101")
        assertTrue(text(R.string.bond_redemption_unavailable) in texts)
        assertRedemption(texts, "3.00", "17.70", "3.37", "14.33", "314.33")
    }

    @Test
    fun valuation_ofMaturedBondHasNoRedemption() {
        bonds.items = listOf(
            bondOf(1, "OTS0101", valuation = valuationOf(accrued = "1.50", current = "301.50", redemption = null))
        )
        openList("OTS0101")

        val texts = cardTexts("OTS0101")
        assertRow(texts, R.string.bond_current_value, money("301.50"))
        assertRow(texts, R.string.bond_accrued, money("1.50"))
        assertAbsent(
            texts,
            R.string.bond_if_redeemed_today,
            R.string.bond_deduction,
            R.string.bond_gross_profit,
            R.string.deposit_tax,
            R.string.deposit_net_interest,
            R.string.bond_payout,
            R.string.bond_redemption_unavailable
        )
    }

    // Period rates

    /** Compares all buttons of each card, so any other button would fail here as well. */
    @Test
    fun cards_offerRedemptionAlwaysAndRateEditingOnlyForBondsWithEditablePeriods() {
        bonds.items = listOf(
            bondOf(1, "OTS0101"),
            rorBond(),
            bondOf(3, "TOS0303", fee = "1.00")
        )
        openList("OTS0101")

        val redeem = text(R.string.bond_redeem)
        // All three bonds are complete and unsettled, so each of them can be deleted too.
        val delete = text(R.string.bond_delete)
        assertEquals(listOf(HIDE_DETAILS, redeem, delete).sorted(), cardButtons("OTS0101").sorted())
        assertEquals(
            listOf(HIDE_DETAILS, text(R.string.bond_edit_rates), redeem, delete).sorted(),
            cardButtons(ROR_SERIES).sorted()
        )
        assertEquals(listOf(HIDE_DETAILS, redeem, delete).sorted(), cardButtons("TOS0303").sorted())
    }

    @Test
    fun ratesForm_hasFieldWithSavedRateForEachEditablePeriod() {
        openRates()

        composeRule.onNode(inRatesForm(context.getString(R.string.bond_rates_title, ROR_SERIES))).assertExists()
        composeRule.onNode(inRatesForm(text(R.string.bond_rates_hint))).assertExists()
        rorBond().periods.take(4).forEach {
            val label = context.getString(R.string.bond_rate_period, it.number, day(it.startDate))
            composeRule.onNode(hasTestTag(BondTestTags.rateField(it.number)) and hasText(label)).assertExists()
        }
        assertEquals(listOf("4", "4,1", "", ""), (1..4).map { rateText(it) })
        composeRule.onNodeWithTag(BondTestTags.rateField(5)).assertDoesNotExist()
    }

    @Test
    fun rates_sendOnlyChangedPeriods() {
        openRates()
        // Equal in value to the saved rate.
        typeRate(1, "4,00")
        typeRate(2, "4,25")
        typeRate(3, "3,75")
        confirmRates()

        waitFor(hasText(text(R.string.success_bond_rates)))
        val expected = UpdateBondRatesRequest(
            listOf(BondRate(2, BigDecimal("4.25")), BondRate(3, BigDecimal("3.75")))
        )
        assertEquals(listOf(ROR_ID to expected), bonds.updateCalls.toList())
    }

    @Test
    fun ratesSuccess_updatesCardBeforeReloadingBondsAndAccounts() {
        bonds.valuationAfterUpdate = valuationOf(current = "10011.00")
        openRates()
        val bondLoads = bonds.loads
        val accountLoads = accounts.loads
        val gate = CompletableDeferred<Unit>().also { bonds.loadGate = it }
        typeRate(3, "3,75")
        confirmRates()

        waitFor(hasText(text(R.string.success_bond_rates)))
        composeRule.onNodeWithTag(BondTestTags.RatesForm).assertDoesNotExist()
        // The reload is still held, so these values come from the response.
        waitFor(hasText(money("10011.00")))
        assertRow(cardTexts(ROR_SERIES), R.string.bond_current_rate, percent("3.75"))
        composeRule.waitUntil(TIMEOUT) { bonds.loads > bondLoads && accounts.loads > accountLoads }
        gate.complete(Unit)
    }

    @Test
    fun rates_showValidationErrorsInFormWithoutSending() {
        openRates()
        confirmRates()
        waitForDisplayed(inRatesForm(text(R.string.error_bond_rates_unchanged)))

        typeRate(3, "0,4")
        confirmRates()
        waitForDisplayed(inRatesForm(text(R.string.error_bond_rate_below_margin)))
        assertEquals(0, bonds.updateCalls.size)
    }

    @Test
    fun ratesApiError_isShownInFormReloadsBothListsAndKeepsTextsForRetry() {
        bonds.updateFailure = bondError("Period 3 is already settled")
        openRates()
        typeRate(2, "4,25")
        typeRate(3, "3,75")
        val bondLoads = bonds.loads
        val accountLoads = accounts.loads
        confirmRates()

        waitForDisplayed(inRatesForm(context.getString(R.string.error_bond_rates, "Period 3 is already settled")))
        composeRule.waitUntil(TIMEOUT) { bonds.loads > bondLoads && accounts.loads > accountLoads }
        composeRule.waitForIdle()
        assertEquals(listOf("4", "4,25", "3,75", ""), (1..4).map { rateText(it) })

        bonds.updateFailure = null
        confirmRates()
        waitFor(hasText(text(R.string.success_bond_rates)))
        val expected = ROR_ID to UpdateBondRatesRequest(
            listOf(BondRate(2, BigDecimal("4.25")), BondRate(3, BigDecimal("3.75")))
        )
        assertEquals(listOf(expected, expected), bonds.updateCalls.toList())
    }

    @Test
    fun rates_areSentOnceForTwoTapsBeforeRecomposition() {
        val gate = CompletableDeferred<Unit>().also { bonds.updateGate = it }
        openRates()
        typeRate(3, "3,75")
        composeRule.onNodeWithTag(BondTestTags.RatesConfirm).clickTwiceBeforeRecomposition()

        composeRule.waitUntil(TIMEOUT) { bonds.updateCalls.isNotEmpty() }
        gate.complete(Unit)
        waitFor(hasText(text(R.string.success_bond_rates)))
        assertEquals(1, bonds.updateCalls.size)
    }

    @Test
    fun pendingRates_disableFormAndIgnoreSystemBack() {
        val gate = CompletableDeferred<Unit>().also { bonds.updateGate = it }
        openRates()
        typeRate(3, "3,75")
        // An open keyboard would consume the back press.
        closeSoftKeyboard()
        confirmRates()
        composeRule.waitUntil(TIMEOUT) { bonds.updateCalls.isNotEmpty() }

        (1..4).forEach { composeRule.onNodeWithTag(BondTestTags.rateField(it)).assertIsNotEnabled() }
        composeRule.onNodeWithTag(BondTestTags.RatesConfirm).assertIsNotEnabled()
        composeRule.onNode(inRatesForm(text(R.string.cancel))).assertIsNotEnabled()
        pressBack()
        composeRule.onNodeWithTag(BondTestTags.RatesForm).assertExists()

        gate.complete(Unit)
        waitFor(hasText(text(R.string.success_bond_rates)))
        assertEquals(1, bonds.updateCalls.size)
    }

    /** The user must still learn what happened when the reload removes the bond and closes its form. */
    @Test
    fun ratesApiError_isShownInSnackbarWhenBondIsGoneAfterReload() {
        openRates()
        typeRate(3, "3,75")
        bonds.items = emptyList()
        bonds.updateFailure = bondError("Bond does not exist or is already redeemed")
        confirmRates()

        waitFor(hasText(text(R.string.bonds_empty)))
        composeRule.onNodeWithTag(BondTestTags.RatesForm).assertDoesNotExist()
        val message = context.getString(R.string.error_bond_rates, "Bond does not exist or is already redeemed")
        waitForDisplayed(hasText(message))
    }

    @Test
    fun ratesApiError_isShownInSnackbarWhenBondIsGoneBeforeTheRequestFails() {
        val gate = CompletableDeferred<Unit>().also { bonds.updateGate = it }
        bonds.updateFailure = bondError("Bond does not exist or is already redeemed")
        val owner = resumedOwner()
        openRates(owner = owner)
        typeRate(3, "3,75")
        confirmRates()
        composeRule.waitUntil(TIMEOUT) { bonds.updateCalls.isNotEmpty() }

        bonds.items = emptyList()
        val bondLoads = bonds.loads
        resumeAgain(owner)
        // The fake answers at once, so the reloaded list has arrived when the screen is idle again.
        composeRule.waitUntil(TIMEOUT) { bonds.loads > bondLoads }
        composeRule.waitForIdle()
        gate.complete(Unit)

        val message = context.getString(R.string.error_bond_rates, "Bond does not exist or is already redeemed")
        waitForDisplayed(hasText(message) and !hasAnyAncestor(hasTestTag(BondTestTags.RatesForm)))
        waitFor(hasText(text(R.string.bonds_empty)))
        composeRule.onNodeWithTag(BondTestTags.RatesForm).assertDoesNotExist()
    }

    @Test
    fun ratesValidationError_isVisibleFromTopOfLongForm() {
        openRates(dorBond())
        assertLongFormIsAtTop()
        confirmRates()

        waitForDisplayed(inRatesForm(text(R.string.error_bond_rates_unchanged)))
    }

    @Test
    fun ratesApiError_isVisibleFromTopOfLongForm() {
        bonds.updateFailure = bondError("Try later")
        openRates(dorBond())
        typeRate(1, "3,75")
        closeSoftKeyboard()
        assertLongFormIsAtTop()
        confirmRates()

        waitForDisplayed(inRatesForm(context.getString(R.string.error_bond_rates, "Try later")))
    }

    @Test
    fun ratesForm_replacesListAndAddButton() {
        openRates()

        composeRule.onNode(isDialog()).assertDoesNotExist()
        composeRule.onNode(hasScrollToNodeAction()).assertDoesNotExist()
        composeRule.onNodeWithText(ROR_SERIES).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(text(R.string.add_action)).assertDoesNotExist()
    }

    @Test
    fun ratesForm_everyOfManyPeriodsCanBeReachedAndTheLastOneSaved() {
        openRates(dorBond())
        (1..24).forEach { period ->
            composeRule.onNodeWithTag(BondTestTags.rateField(period)).performScrollTo()
            assertRateFieldIsFullyDisplayed(period)
        }

        typeRate(24, "3,75")
        closeSoftKeyboard()
        confirmRates()

        waitFor(hasText(text(R.string.success_bond_rates)))
        val expected = UpdateBondRatesRequest(listOf(BondRate(24, BigDecimal("3.75"))))
        assertEquals(listOf(dorBond().id to expected), bonds.updateCalls.toList())
    }

    @Test
    fun ratesForm_errorAndButtonsStayBelowTheLastOfManyFields() {
        openRates(dorBond())
        confirmRates()
        val error = inRatesForm(text(R.string.error_bond_rates_unchanged))
        waitForDisplayed(error)
        composeRule.onNodeWithTag(BondTestTags.rateField(24)).performScrollTo()

        assertRateFieldIsFullyDisplayed(24)
        val fieldBottom = composeRule.onNodeWithTag(BondTestTags.rateField(24))
            .fetchSemanticsNode().boundsInRoot.bottom
        listOf(error, inRatesForm(text(R.string.cancel)), hasTestTag(BondTestTags.RatesConfirm)).forEach {
            composeRule.onNode(it).assertIsDisplayed()
            val top = topOf(it)
            assertTrue("${it.description} at $top overlaps the field ending at $fieldBottom", top >= fieldBottom)
        }
    }

    @Test
    fun ratesForm_cancelKeepsListPosition() {
        bonds.items = (11L..16L).map { bondOf(it, "OTS$it") } + rorBond() + (17L..19L).map { bondOf(it, "OTS$it") }
        openList("OTS11")
        expand(ROR_SERIES)
        scrollToRatesButton()
        val positionBefore = topOf(ratesButton())
        composeRule.onNode(ratesButton()).performClick()
        waitFor(hasTestTag(BondTestTags.RatesForm))
        composeRule.onNode(inRatesForm(text(R.string.cancel))).performClick()
        composeRule.onNodeWithTag(BondTestTags.RatesForm).assertDoesNotExist()

        waitForDisplayed(ratesButton())
        assertEquals(positionBefore, topOf(ratesButton()), 1f)
    }

    @Test
    fun ratesForm_keepsTypedTextsAfterStateRestoration() {
        bonds.items = listOf(rorBond())
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent(screenContent())
        waitFor(hasText(ROR_SERIES))
        expand(ROR_SERIES)
        showRates()
        typeRate(2, "4,25")
        typeRate(3, "3,75")
        closeSoftKeyboard()

        restorationTester.emulateSavedInstanceStateRestore()

        waitFor(hasTestTag(BondTestTags.RatesForm))
        assertEquals(listOf("4", "4,25", "3,75", ""), (1..4).map { rateText(it) })
    }

    @Test
    fun ratesForm_showsReloadedRatesOnlyInUntouchedFields() {
        val owner = resumedOwner()
        openRates(owner = owner)
        typeRate(2, "4,25")

        val reloadedRates = mapOf(1 to "4.5000", 2 to "4.2000", 3 to "3.9000")
        bonds.items = bonds.items.map { bond ->
            bond.copy(
                periods = bond.periods.map { period ->
                    period.copy(annualRate = reloadedRates[period.number]?.let { BigDecimal(it) })
                }
            )
        }
        resumeAgain(owner)

        waitFor(hasTestTag(BondTestTags.rateField(1)) and hasText("4,5"))
        assertEquals(listOf("4,5", "4,25", "3,9", ""), (1..4).map { rateText(it) })
    }

    @Test
    fun ratesForm_isClosedByCancelAndSystemBackWithoutSending() {
        openRates()
        typeRate(3, "3,75")
        composeRule.onNode(inRatesForm(text(R.string.cancel))).performClick()
        composeRule.onNodeWithTag(BondTestTags.RatesForm).assertDoesNotExist()

        showRates()
        closeSoftKeyboard()
        pressBack()
        composeRule.onNodeWithTag(BondTestTags.RatesForm).assertDoesNotExist()
        composeRule.onNodeWithText(ROR_SERIES).assertExists()
        assertEquals(0, bonds.updateCalls.size)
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
        waitForDisplayed(inForm(text(R.string.error_deposit_account)))

        selectAccount("Main")
        save()
        waitForDisplayed(inForm(text(R.string.error_bond_type)))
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
        composeRule.onNodeWithContentDescription(text(R.string.add_action)).assertDoesNotExist()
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
        composeRule.onNode(inForm(polishDate(purchaseDate))).assertExists()
        composeRule.onNodeWithTag(BondTestTags.Deduct).performScrollTo().performClick()
        val bondLoads = bonds.loads
        val accountLoads = accounts.loads
        save()

        waitForDisplayed(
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

    /** All fields differ from their defaults, so a lost value changes the request. */
    @Test
    fun form_keepsAllValuesAfterStateRestoration() {
        val purchaseDate = today.minusDays(40)
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent(screenContent())
        showForm()
        fillForm()
        type(R.string.bond_purchase_price, "99,90")
        closeSoftKeyboard()
        pickPurchaseDate(purchaseDate)
        composeRule.onNodeWithTag(BondTestTags.Deduct).performScrollTo().performClick()

        restorationTester.emulateSavedInstanceStateRestore()

        waitFor(hasTestTag(BondTestTags.Form))
        save()
        waitFor(hasText(text(R.string.success_bond_created)))
        val expected = edoRequest.copy(
            purchasePrice = BigDecimal("99.90"),
            purchaseDate = purchaseDate.toString(),
            deductFromAccount = false
        )
        assertEquals(listOf(expected), bonds.createCalls.toList())
    }

    @Test
    fun openForm_keepsValuesAfterResume() {
        val owner = resumedOwner()
        openScreen(owner)
        showForm()
        fillForm()
        val bondLoads = bonds.loads
        val accountLoads = accounts.loads

        resumeAgain(owner)
        composeRule.waitUntil(TIMEOUT) { bonds.loads > bondLoads && accounts.loads > accountLoads }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(BondTestTags.Form).assertExists()
        save()
        waitFor(hasText(text(R.string.success_bond_created)))
        assertEquals(listOf(edoRequest), bonds.createCalls.toList())
    }

    // Tabs and purchased quantity

    @Test
    fun tabs_separateActiveAndClosedBondsAndOnlyActiveOffersAdding() {
        bonds.items = listOf(bondOf(1, "OTS0101"))
        bonds.closedItems = listOf(closedOf(1, "OTS0909"))
        openList("OTS0101")

        composeRule.onNode(hasTestTag(BondTestTags.ActiveTab) and hasText(text(R.string.bonds_tab_active)))
            .assertIsSelected()
        composeRule.onNode(hasTestTag(BondTestTags.ClosedTab) and hasText(text(R.string.bonds_tab_closed)))
            .assertExists()
        composeRule.onNodeWithText("OTS0909").assertDoesNotExist()
        composeRule.onNodeWithContentDescription(text(R.string.add_action)).assertIsDisplayed()

        showClosed()
        waitFor(hasText("OTS0909"))
        composeRule.onNodeWithTag(BondTestTags.ClosedTab).assertIsSelected()
        composeRule.onNodeWithText("OTS0101").assertDoesNotExist()
        composeRule.onNodeWithContentDescription(text(R.string.add_action)).assertDoesNotExist()

        composeRule.onNodeWithTag(BondTestTags.ActiveTab).performClick()
        waitFor(hasText("OTS0101"))
        composeRule.onNodeWithContentDescription(text(R.string.add_action)).assertIsDisplayed()
    }

    @Test
    fun card_showsPurchasedQuantityOnlyWhenSomeBondsWereRedeemed() {
        bonds.items = listOf(
            bondOf(1, "OTS0101", quantity = 6).copy(purchasedQuantity = 10),
            bondOf(2, "OTS0202", quantity = 3)
        )
        openList("OTS0101")

        val partly = cardTexts("OTS0101")
        assertTrue(context.getString(R.string.bond_summary, 6, money("600.00")) in partly)
        assertRow(partly, R.string.bond_purchased_quantity, "10")
        assertAbsent(cardTexts("OTS0202"), R.string.bond_purchased_quantity)
    }

    // Closed bonds

    @Test
    fun closedCard_ofEarlyRedemptionShowsNegativeProfitWithoutInterestAndTax() {
        val closed = closedOf(1, "TOS0101", price = "99.50", payout = "398.00", netProfit = "-1.60")
        bonds.closedItems = listOf(closed)
        openClosed("TOS0101")
        waitFor(hasText("Main"))

        val texts = cardTexts("TOS0101")
        assertTrue(context.getString(R.string.bond_summary, 4, money("400.00")) in texts)
        assertRow(texts, R.string.deposit_account, "Main")
        assertRow(texts, R.string.bond_purchase_price, money("99.90"))
        assertRow(texts, R.string.bond_purchase_date, day(closed.purchaseDate))
        assertRow(texts, R.string.bond_redeemed_on, day(closed.redemptionDate))
        assertRow(texts, R.string.bond_redemption_price, money("99.50"))
        assertRow(texts, R.string.bond_payout, money("398.00"))
        assertRow(texts, R.string.deposit_net_interest, money("-1.60"))
        assertAbsent(texts, R.string.deposit_gross_interest, R.string.deposit_tax)
        assertEquals(emptyList<String>(), cardButtons("TOS0101"))
    }

    @Test
    fun closedCard_ofMaturityRedemptionShowsInterestAndTaxWithoutPrice() {
        bonds.closedItems = listOf(
            closedOf(
                1, "OTS0101", accountId = 99, price = null, payout = "404.45", netProfit = "4.05",
                grossInterest = "5.00", tax = "0.95"
            )
        )
        openClosed("OTS0101")

        val texts = cardTexts("OTS0101")
        assertRow(texts, R.string.deposit_account, context.getString(R.string.deposit_account_unknown, 99))
        assertRow(texts, R.string.bond_payout, money("404.45"))
        assertRow(texts, R.string.deposit_net_interest, money("4.05"))
        assertRow(texts, R.string.deposit_gross_interest, money("5.00"))
        assertRow(texts, R.string.deposit_tax, money("0.95"))
        assertAbsent(texts, R.string.bond_redemption_price)
    }

    @Test
    fun closedList_keepsApiOrder() {
        bonds.closedItems = listOf(closedOf(2, "OTS0202"), closedOf(3, "OTS0303"), closedOf(1, "OTS0101"))
        openClosed("OTS0202")

        val inOrder = mutableListOf<String>()
        bonds.closedItems.indices.forEach { index ->
            composeRule.onNode(hasScrollToNodeAction()).performScrollToIndex(index)
            inOrder += titlesFromTop("OTS0101", "OTS0202", "OTS0303").filterNot { it in inOrder }
        }
        assertEquals(listOf("OTS0202", "OTS0303", "OTS0101"), inOrder.toList())
    }

    /** One bond can be redeemed in several parts, so the bond id is not unique in this list. */
    @Test
    fun closedList_showsEveryRedemptionOfOneBond() {
        bonds.closedItems = listOf(
            closedOf(2, "OTS0101", quantity = 1).copy(id = 1),
            closedOf(1, "OTS0101", quantity = 2).copy(id = 1)
        )
        openScreen()
        showClosed()
        val second = context.getString(R.string.bond_summary, 2, money("200.00"))

        waitFor(hasText(context.getString(R.string.bond_summary, 1, money("100.00"))))
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(second))
        composeRule.onNodeWithText(second).assertExists()
    }

    @Test
    fun closedList_showsEmptyStateOnlyAfterSuccessfulLoad() {
        val gate = CompletableDeferred<Unit>().also { bonds.closedGate = it }
        openScreen()
        showClosed()
        composeRule.waitUntil(TIMEOUT) { bonds.closedLoads > 0 }
        composeRule.onNodeWithText(text(R.string.bonds_closed_empty)).assertDoesNotExist()

        gate.complete(Unit)

        waitFor(hasText(text(R.string.bonds_closed_empty)))
    }

    @Test
    fun closedLoadError_isReportedAndNotShownAsEmptyList() {
        bonds.closedFailure = bondError("Database is down")
        openScreen()
        showClosed()

        waitForDisplayed(hasText(context.getString(R.string.error_bond_closed_load, "Database is down")))
        composeRule.onNodeWithText(text(R.string.bonds_closed_empty)).assertDoesNotExist()
    }

    @Test
    fun closedLoadError_staysWithRetryUntilALoadSucceeds() {
        val message = context.getString(R.string.error_bond_closed_load, "Database is down")
        bonds.closedFailure = bondError("Database is down")
        openScreen()
        showClosed()
        composeRule.awaitLoadError(message)
        composeRule.onNodeWithText(text(R.string.bonds_closed_empty)).assertDoesNotExist()

        val gate = CompletableDeferred<Unit>().also { bonds.closedGate = it }
        bonds.closedFailure = null
        bonds.closedItems = listOf(closedOf(1, "OTS0101"))
        composeRule.retry { bonds.closedLoads }
        composeRule.assertNoLoadError(message)

        gate.complete(Unit)
        waitFor(hasText("OTS0101"))
        composeRule.assertNoLoadError(message)
    }

    @Test
    fun resume_reloadsClosedBondsAndKeepsListWhileRefreshingAndAfterFailure() {
        bonds.closedItems = listOf(closedOf(1, "OTS0101"))
        val owner = resumedOwner()
        openScreen(owner)
        showClosed()
        waitFor(hasText("OTS0101"))
        var closedLoads = bonds.closedLoads

        val gate = CompletableDeferred<Unit>().also { bonds.closedGate = it }
        resumeAgain(owner)
        composeRule.waitUntil(TIMEOUT) { bonds.closedLoads > closedLoads }
        composeRule.onNodeWithText("OTS0101").assertIsDisplayed()
        bonds.closedItems = listOf(closedOf(2, "OTS0202"))
        gate.complete(Unit)
        waitFor(hasText("OTS0202"))

        bonds.closedGate = null
        bonds.closedFailure = bondError("Database is down")
        closedLoads = bonds.closedLoads
        resumeAgain(owner)
        composeRule.waitUntil(TIMEOUT) { bonds.closedLoads > closedLoads }
        waitForDisplayed(hasText(context.getString(R.string.error_bond_closed_load, "Database is down")))
        composeRule.onNodeWithText("OTS0202").assertIsDisplayed()
    }

    // Redeem form

    @Test
    fun redeemForm_isFullScreenWithEmptyFieldsAndTodayAsDate() {
        openRedeem(oldBond(quantity = 7).copy(purchasedQuantity = 10))

        composeRule.onNode(inRedeemForm(context.getString(R.string.bond_redeem_title, "OTS0101"))).assertExists()
        composeRule.onNode(
            hasTestTag(BondTestTags.RedeemQuantity) and hasText(context.getString(R.string.bond_redeem_quantity, 7))
        ).assertExists()
        composeRule.onNode(hasTestTag(BondTestTags.RedeemPrice) and hasText(text(R.string.bond_redeem_price)))
            .assertExists()
        assertEquals("", fieldText(BondTestTags.RedeemQuantity))
        assertEquals("", fieldText(BondTestTags.RedeemPrice))
        composeRule.onNode(inRedeemForm(text(R.string.bond_redeem_date))).assertExists()
        composeRule.onNode(inRedeemForm(text(R.string.deposit_today)) and hasClickAction()).assertExists()
        composeRule.onNode(inRedeemForm(text(R.string.cancel))).assertIsDisplayed()
        composeRule.onNode(hasTestTag(BondTestTags.RedeemConfirm) and hasText(text(R.string.save)))
            .assertIsDisplayed()
            .assertIsEnabled()
        composeRule.onNodeWithText(text(R.string.bond_redeem_check_closed)).assertDoesNotExist()

        composeRule.onNode(isDialog()).assertDoesNotExist()
        composeRule.onNode(hasScrollToNodeAction()).assertDoesNotExist()
        composeRule.onNodeWithTag(BondTestTags.ActiveTab).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(text(R.string.add_action)).assertDoesNotExist()
    }

    @Test
    fun redeemForm_isClosedByCancelAndSystemBackAndStartsEmptyAgain() {
        openRedeem()
        fillRedeem("2", "100,81")
        cancelRedeem()
        composeRule.onNodeWithTag(BondTestTags.RedeemForm).assertDoesNotExist()

        showRedeem("OTS0101")
        assertEquals("", fieldText(BondTestTags.RedeemQuantity))
        assertEquals("", fieldText(BondTestTags.RedeemPrice))
        closeSoftKeyboard()
        pressBack()
        composeRule.onNodeWithTag(BondTestTags.RedeemForm).assertDoesNotExist()
        composeRule.onNodeWithText("OTS0101").assertExists()
        assertEquals(0, bonds.redeemCalls.size)
    }

    @Test
    fun redeem_showsValidationErrorsInFormWithoutSending() {
        openRedeem()
        confirmRedeem()
        waitForDisplayed(inRedeemForm(text(R.string.error_bond_redeem_quantity)))

        fillRedeem("4", "100")
        confirmRedeem()
        waitForDisplayed(inRedeemForm(text(R.string.error_bond_redeem_quantity)))

        fillRedeem("3", "99,999")
        confirmRedeem()
        waitForDisplayed(inRedeemForm(text(R.string.error_bond_redeem_price)))
        assertEquals(0, bonds.redeemCalls.size)
    }

    @Test
    fun redeem_rejectsTodayForBondWhichHasReachedMaturity() {
        openRedeem(maturedBond())
        fillRedeem("1", "100")
        confirmRedeem()

        waitForDisplayed(inRedeemForm(text(R.string.error_bond_redeem_matured)))
        assertEquals(0, bonds.redeemCalls.size)
    }

    @Test
    fun redeemAmount_isShownOnlyWhileBothFieldsAreValid() {
        openRedeem()
        assertNoRedeemAmount()
        typeRedeem(BondTestTags.RedeemQuantity, "2")
        assertNoRedeemAmount()

        typeRedeem(BondTestTags.RedeemPrice, "100,81")
        waitFor(inRedeemForm(money("201.62")))
        composeRule.onNode(inRedeemForm(text(R.string.bond_redeem_amount))).assertExists()

        typeRedeem(BondTestTags.RedeemQuantity, "3")
        waitFor(inRedeemForm(money("302.43")))

        typeRedeem(BondTestTags.RedeemPrice, "x")
        assertNoRedeemAmount()
        typeRedeem(BondTestTags.RedeemPrice, "99,50")
        typeRedeem(BondTestTags.RedeemQuantity, "1,5")
        assertNoRedeemAmount()
    }

    @Test
    fun redeemHint_isShownWhenInterestWasPaidShortlyBeforeToday() {
        val paymentDate = today.minusDays(7)
        openRedeem(paidBond(paymentDate))

        waitFor(inRedeemForm(context.getString(R.string.bond_redeem_interest_hint, polishDate(paymentDate))))
    }

    /** Money which arrived on the payment day already contains the interest. */
    @Test
    fun redeemHint_followsTheChosenDate() {
        val paymentDate = today.minusDays(3)
        openRedeem(paidBond(paymentDate))
        val hint = context.getString(R.string.bond_redeem_interest_hint, polishDate(paymentDate))
        waitFor(inRedeemForm(hint))

        pickRedemptionDate(paymentDate)

        composeRule.onNodeWithText(hint).assertDoesNotExist()
    }

    @Test
    fun redeemHint_isNotShownEightDaysAfterPayment() {
        val paymentDate = today.minusDays(8)
        openRedeem(paidBond(paymentDate))

        composeRule.onNodeWithText(context.getString(R.string.bond_redeem_interest_hint, polishDate(paymentDate)))
            .assertDoesNotExist()
    }

    @Test
    fun redeemHint_isNotShownForPaymentBeforeTheBondWasRecorded() {
        val paymentDate = today.minusDays(3)
        openRedeem(paidBond(paymentDate, recordedDate = today.minusDays(2)))

        composeRule.onNodeWithText(context.getString(R.string.bond_redeem_interest_hint, polishDate(paymentDate)))
            .assertDoesNotExist()
    }

    @Test
    fun redeemDatePicker_isLimitedFromRecordingDayToToday() {
        openRedeem(oldBond())

        val limits = pickRedemptionDate(today.minusDays(5))

        assertEquals(today.minusDays(30) to today, limits)
        composeRule.onNode(inRedeemForm(polishDate(today.minusDays(5)))).assertExists()
    }

    @Test
    fun redeemDatePicker_endsBeforeMaturity() {
        openRedeem(maturedBond())

        val limits = pickRedemptionDate(today.minusDays(5))

        assertEquals(today.minusDays(30) to today.minusDays(4), limits)
    }

    @Test
    fun redeem_sendsRequestClosesFormReloadsListsAndStaysOnActiveTab() {
        openRedeem(oldBond(quantity = 5))
        fillRedeem("2", "100,81")
        val bondLoads = bonds.loads
        val closedLoads = bonds.closedLoads
        val accountLoads = accounts.loads
        confirmRedeem()

        waitFor(hasText(context.getString(R.string.success_bond_redeemed, money("201.62"))))
        composeRule.onNodeWithTag(BondTestTags.RedeemForm).assertDoesNotExist()
        composeRule.waitUntil(TIMEOUT) {
            bonds.loads > bondLoads && bonds.closedLoads > closedLoads && accounts.loads > accountLoads
        }
        composeRule.onNodeWithTag(BondTestTags.ActiveTab).assertIsSelected()
        waitFor(hasText(context.getString(R.string.bond_summary, 3, money("300.00"))))
        assertEquals(listOf(1L to RedeemBondRequest(2, BigDecimal("100.81"), null)), bonds.redeemCalls.toList())

        showClosed()
        waitFor(hasText(context.getString(R.string.bond_summary, 2, money("200.00"))))
    }

    @Test
    fun redeem_isSentOnceForTwoTapsBeforeRecomposition() {
        val gate = CompletableDeferred<Unit>().also { bonds.redeemGate = it }
        openRedeem()
        fillRedeem("1", "100")
        composeRule.onNodeWithTag(BondTestTags.RedeemConfirm).clickTwiceBeforeRecomposition()

        composeRule.waitUntil(TIMEOUT) { bonds.redeemCalls.isNotEmpty() }
        gate.complete(Unit)
        waitFor(hasText(context.getString(R.string.success_bond_redeemed, money("100"))))
        assertEquals(1, bonds.redeemCalls.size)
    }

    @Test
    fun pendingRedemption_disablesFormAndIgnoresSystemBack() {
        val gate = CompletableDeferred<Unit>().also { bonds.redeemGate = it }
        openRedeem()
        fillRedeem("1", "100")
        confirmRedeem()
        composeRule.waitUntil(TIMEOUT) { bonds.redeemCalls.isNotEmpty() }

        listOf(
            hasTestTag(BondTestTags.RedeemQuantity),
            hasTestTag(BondTestTags.RedeemPrice),
            hasTestTag(BondTestTags.RedeemConfirm),
            inRedeemForm(text(R.string.deposit_today)),
            inRedeemForm(text(R.string.cancel))
        ).forEach { composeRule.onNode(it).assertIsNotEnabled() }
        pressBack()
        composeRule.onNodeWithTag(BondTestTags.RedeemForm).assertExists()

        gate.complete(Unit)
        waitFor(hasText(context.getString(R.string.success_bond_redeemed, money("100"))))
        assertEquals(1, bonds.redeemCalls.size)
    }

    @Test
    fun redeemApiError_keepsValuesReloadsListsAndAllowsRetryAfterClosedBondsLoad() {
        bonds.redeemFailure = bondError("Price is out of range")
        openRedeem(oldBond())
        fillRedeem("2", "100,81")
        val date = today.minusDays(5)
        pickRedemptionDate(date)
        val bondLoads = bonds.loads
        val closedLoads = bonds.closedLoads
        val accountLoads = accounts.loads
        confirmRedeem()

        waitForDisplayed(inRedeemForm(context.getString(R.string.error_bond_redeem, "Price is out of range")))
        composeRule.waitUntil(TIMEOUT) {
            bonds.loads > bondLoads && bonds.closedLoads > closedLoads && accounts.loads > accountLoads
        }
        waitForSavingUnblocked()
        composeRule.onNodeWithText(text(R.string.bond_redeem_check_closed)).assertDoesNotExist()
        composeRule.onNodeWithText(text(R.string.bond_reload)).assertDoesNotExist()
        assertEquals("2", fieldText(BondTestTags.RedeemQuantity))
        assertEquals("100,81", fieldText(BondTestTags.RedeemPrice))

        bonds.redeemFailure = null
        confirmRedeem()
        waitFor(hasText(context.getString(R.string.success_bond_redeemed, money("201.62"))))
        val expected = 1L to RedeemBondRequest(2, BigDecimal("100.81"), date.toString())
        assertEquals(listOf(expected, expected), bonds.redeemCalls.toList())
    }

    /** A load which began before the error may not contain the redemption saved by the failed request. */
    @Test
    fun redeemApiError_blocksSavingUntilClosedLoadStartedAfterTheErrorSucceeds() {
        val redeemGate = CompletableDeferred<Unit>().also { bonds.redeemGate = it }
        bonds.redeemFailure = bondError("Try later")
        val owner = resumedOwner()
        openRedeem(owner = owner)
        fillRedeem("1", "100")
        confirmRedeem()
        composeRule.waitUntil(TIMEOUT) { bonds.redeemCalls.isNotEmpty() }

        val earlierLoad = CompletableDeferred<Unit>().also { bonds.closedGate = it }
        var closedLoads = bonds.closedLoads
        resumeAgain(owner)
        composeRule.waitUntil(TIMEOUT) { bonds.closedLoads > closedLoads }

        val laterLoad = CompletableDeferred<Unit>().also { bonds.closedGate = it }
        closedLoads = bonds.closedLoads
        redeemGate.complete(Unit)
        waitFor(inRedeemForm(context.getString(R.string.error_bond_redeem, "Try later")))
        composeRule.waitUntil(TIMEOUT) { bonds.closedLoads > closedLoads }
        assertSavingBlocked()

        earlierLoad.complete(Unit)
        composeRule.waitForIdle()
        assertSavingBlocked()
        composeRule.onNodeWithText(text(R.string.bond_reload)).assertDoesNotExist()

        laterLoad.complete(Unit)
        waitForSavingUnblocked()
        composeRule.onNodeWithText(text(R.string.bond_redeem_check_closed)).assertDoesNotExist()
    }

    @Test
    fun redeemApiError_doesNotCountClosedLoadFinishedWhileTheRequestWasPending() {
        val redeemGate = CompletableDeferred<Unit>().also { bonds.redeemGate = it }
        bonds.redeemFailure = bondError("Try later")
        val owner = resumedOwner()
        openRedeem(owner = owner)
        fillRedeem("1", "100")
        confirmRedeem()
        composeRule.waitUntil(TIMEOUT) { bonds.redeemCalls.isNotEmpty() }
        var closedLoads = bonds.closedLoads
        resumeAgain(owner)
        composeRule.waitUntil(TIMEOUT) { bonds.closedLoads > closedLoads }
        composeRule.waitForIdle()

        val laterLoad = CompletableDeferred<Unit>().also { bonds.closedGate = it }
        closedLoads = bonds.closedLoads
        redeemGate.complete(Unit)
        waitFor(inRedeemForm(context.getString(R.string.error_bond_redeem, "Try later")))
        composeRule.waitUntil(TIMEOUT) { bonds.closedLoads > closedLoads }
        assertSavingBlocked()

        laterLoad.complete(Unit)
        waitForSavingUnblocked()
    }

    @Test
    fun redeemApiError_staysBlockedAfterFailedClosedLoadsUntilReloadSucceeds() {
        openRedeem()
        fillRedeem("1", "100")
        bonds.redeemFailure = bondError("Try later")
        bonds.closedFailure = bondError("Database is down")
        confirmRedeem()

        waitFor(inRedeemForm(text(R.string.bond_reload)))
        assertSavingBlocked()

        var closedLoads = bonds.closedLoads
        reload()
        composeRule.waitUntil(TIMEOUT) { bonds.closedLoads > closedLoads }
        waitFor(inRedeemForm(text(R.string.bond_reload)))
        assertSavingBlocked()

        bonds.closedFailure = null
        val gate = CompletableDeferred<Unit>().also { bonds.closedGate = it }
        closedLoads = bonds.closedLoads
        reload()
        composeRule.waitUntil(TIMEOUT) { bonds.closedLoads > closedLoads }
        assertSavingBlocked()

        gate.complete(Unit)
        waitForSavingUnblocked()
        composeRule.onNodeWithText(text(R.string.bond_redeem_check_closed)).assertDoesNotExist()
        composeRule.onNodeWithText(text(R.string.bond_reload)).assertDoesNotExist()
        assertEquals(1, bonds.redeemCalls.size)
    }

    @Test
    fun redeemBlock_holdsForAnyBondAfterCancelAndReopen() {
        bonds.items = listOf(bondOf(1, "OTS0101"), bondOf(2, "OTS0202"))
        openList("OTS0101")
        showRedeem("OTS0101")
        fillRedeem("1", "100")
        bonds.redeemFailure = bondError("Try later")
        val gate = CompletableDeferred<Unit>().also { bonds.closedGate = it }
        confirmRedeem()
        waitFor(inRedeemForm(context.getString(R.string.error_bond_redeem, "Try later")))

        cancelRedeem()
        showRedeem("OTS0101")
        assertSavingBlocked()
        cancelRedeem()
        showRedeem("OTS0202")
        assertSavingBlocked()

        gate.complete(Unit)
        waitForSavingUnblocked()
        assertEquals(1, bonds.redeemCalls.size)
    }

    @Test
    fun redeemBlock_offersReloadAfterCancelAndReopen() {
        openRedeem()
        fillRedeem("1", "100")
        bonds.redeemFailure = bondError("Try later")
        bonds.closedFailure = bondError("Database is down")
        confirmRedeem()
        waitFor(inRedeemForm(text(R.string.bond_reload)))

        cancelRedeem()
        showRedeem("OTS0101")

        assertSavingBlocked()
        bonds.closedFailure = null
        waitFor(inRedeemForm(text(R.string.bond_reload)))
        reload()
        waitForSavingUnblocked()
    }

    @Test
    fun redeemBlock_survivesStateRestoration() {
        bonds.items = listOf(bondOf(1, "OTS0101"))
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent(screenContent())
        waitFor(hasText("OTS0101"))
        showRedeem("OTS0101")
        fillRedeem("1", "100")
        bonds.redeemFailure = bondError("Try later")
        // Also holds the loads started after the restoration.
        val gate = CompletableDeferred<Unit>().also { bonds.closedGate = it }
        confirmRedeem()
        waitFor(inRedeemForm(context.getString(R.string.error_bond_redeem, "Try later")))

        restorationTester.emulateSavedInstanceStateRestore()

        waitFor(hasTestTag(BondTestTags.RedeemForm))
        assertSavingBlocked()
        assertEquals("1", fieldText(BondTestTags.RedeemQuantity))
        assertEquals("100", fieldText(BondTestTags.RedeemPrice))
        gate.complete(Unit)
        waitForSavingUnblocked()
    }

    @Test
    fun redeemBlock_survivesStateRestorationWhenTheClosedLoadKeepsFailing() {
        bonds.items = listOf(bondOf(1, "OTS0101"))
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent(screenContent())
        waitFor(hasText("OTS0101"))
        showRedeem("OTS0101")
        fillRedeem("1", "100")
        bonds.redeemFailure = bondError("Try later")
        bonds.closedFailure = bondError("Database is down")
        confirmRedeem()
        waitFor(inRedeemForm(text(R.string.bond_reload)))

        restorationTester.emulateSavedInstanceStateRestore()

        waitFor(inRedeemForm(text(R.string.bond_reload)))
        assertSavingBlocked()
        bonds.closedFailure = null
        reload()
        waitForSavingUnblocked()
    }

    /** All fields differ from their defaults, so a lost value changes the request. */
    @Test
    fun redeemForm_keepsAllValuesAfterStateRestoration() {
        bonds.items = listOf(oldBond())
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent(screenContent())
        waitFor(hasText("OTS0101"))
        showRedeem("OTS0101")
        fillRedeem("2", "100,81")
        val date = today.minusDays(5)
        pickRedemptionDate(date)

        restorationTester.emulateSavedInstanceStateRestore()

        waitFor(hasTestTag(BondTestTags.RedeemForm))
        confirmRedeem()
        waitFor(hasText(context.getString(R.string.success_bond_redeemed, money("201.62"))))
        assertEquals(
            listOf(1L to RedeemBondRequest(2, BigDecimal("100.81"), date.toString())),
            bonds.redeemCalls.toList()
        )
    }

    @Test
    fun redeemApiError_isShownInSnackbarWhenBondIsGoneAfterReload() {
        openRedeem()
        fillRedeem("1", "100")
        bonds.items = emptyList()
        bonds.redeemFailure = bondError("Bond does not exist or is already redeemed")
        confirmRedeem()

        waitFor(hasText(text(R.string.bonds_empty)))
        composeRule.onNodeWithTag(BondTestTags.RedeemForm).assertDoesNotExist()
        val message = context.getString(R.string.error_bond_redeem, "Bond does not exist or is already redeemed")
        waitForDisplayed(hasText(message))
    }

    @Test
    fun redeemApiError_isShownInSnackbarWhenBondIsGoneBeforeTheRequestFails() {
        val gate = CompletableDeferred<Unit>().also { bonds.redeemGate = it }
        bonds.redeemFailure = bondError("Bond does not exist or is already redeemed")
        val owner = resumedOwner()
        openRedeem(owner = owner)
        fillRedeem("1", "100")
        confirmRedeem()
        composeRule.waitUntil(TIMEOUT) { bonds.redeemCalls.isNotEmpty() }

        bonds.items = emptyList()
        val bondLoads = bonds.loads
        resumeAgain(owner)
        composeRule.waitUntil(TIMEOUT) { bonds.loads > bondLoads }
        composeRule.waitForIdle()
        gate.complete(Unit)

        val message = context.getString(R.string.error_bond_redeem, "Bond does not exist or is already redeemed")
        waitForDisplayed(hasText(message) and !hasAnyAncestor(hasTestTag(BondTestTags.RedeemForm)))
        waitFor(hasText(text(R.string.bonds_empty)))
        composeRule.onNodeWithTag(BondTestTags.RedeemForm).assertDoesNotExist()
    }

    @Test
    fun redeemForm_errorAndButtonsStayVisibleWithLargeFonts() {
        bonds.items = listOf(paidBond(today.minusDays(3)))
        composeRule.setContent(screenContent(fontScale = 2f))
        waitFor(hasText("ROR0101"))
        showRedeem("ROR0101")
        fillRedeem("1", "100")
        typeRedeem(BondTestTags.RedeemQuantity, "99")
        closeSoftKeyboard()
        confirmRedeem()

        waitForDisplayed(inRedeemForm(text(R.string.error_bond_redeem_quantity)))
        composeRule.onNode(inRedeemForm(text(R.string.cancel))).assertIsDisplayed()
        composeRule.onNodeWithTag(BondTestTags.RedeemConfirm).assertIsDisplayed()
        composeRule.onNodeWithTag(BondTestTags.RedeemPrice).performScrollTo().assertIsDisplayed()
    }

    // Automatic payouts

    @Test
    fun card_showsMissingRatesAsErrorAndBondStaysListed() {
        bonds.items = listOf(bondOf(1, "OTS0101").copy(missingRates = listOf(2, 3)), bondOf(2, "OTS0202"))
        openList("OTS0101")

        val message = context.getString(R.string.bond_missing_rates, "2, 3")
        assertTrue(message in cardTexts("OTS0101"))
        val layouts = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(message)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        // The default theme of the tested screen.
        assertEquals(lightColorScheme().error, layouts.single().layoutInput.style.color)
        val prefix = context.getString(R.string.bond_missing_rates, "|").substringBefore("|")
        assertFalse(cardTexts("OTS0202").any { it.startsWith(prefix) })
    }

    @Test
    fun card_showsMaturityPaymentDateOnlyWhenItDiffersFromMaturityDate() {
        val moved = bondOf(1, "OTS0101")
        val paymentDate = LocalDate.parse(moved.maturityDate).plusDays(2).toString()
        val same = bondOf(2, "OTS0202")
        bonds.items = listOf(
            moved.copy(maturityPaymentDate = paymentDate),
            same.copy(maturityPaymentDate = same.maturityDate),
            bondOf(3, "OTS0303")
        )
        openList("OTS0101")

        assertRow(cardTexts("OTS0101"), R.string.bond_maturity_payment_date, day(paymentDate))
        assertAbsent(cardTexts("OTS0202"), R.string.bond_maturity_payment_date)
        assertAbsent(cardTexts("OTS0303"), R.string.bond_maturity_payment_date)
    }

    @Test
    fun card_showsPaidInterestAndTogglesPayoutsOfSettledPeriods() {
        bonds.items = listOf(settledBond(1, "ROR0101"))
        openList("ROR0101")

        val collapsed = cardTexts("ROR0101")
        assertRow(collapsed, R.string.bond_paid_interest, money("66.42"))
        assertTrue(text(R.string.bond_show_payouts) in collapsed)
        assertFalse(text(R.string.bond_hide_payouts) in collapsed)
        assertNoPayoutRows(collapsed)

        togglePayouts("ROR0101", R.string.bond_show_payouts)
        val expanded = cardTexts("ROR0101")
        assertPayoutRows(expanded)
        assertFalse(text(R.string.bond_show_payouts) in expanded)

        togglePayouts("ROR0101", R.string.bond_hide_payouts)
        assertNoPayoutRows(cardTexts("ROR0101"))
    }

    @Test
    fun cards_withoutSettlementShowNoPaidInterest() {
        bonds.items = listOf(rorBond())
        bonds.closedItems = listOf(closedRor(price = "100.00", settled = false))
        openList(ROR_SERIES)
        assertAbsent(cardTexts(ROR_SERIES), R.string.bond_paid_interest, R.string.bond_show_payouts)

        showClosed()
        waitFor(hasText(CLOSED_SERIES))
        assertAbsent(cardTexts(CLOSED_SERIES), R.string.bond_paid_interest, R.string.bond_show_payouts)
    }

    @Test
    fun expandedPayouts_arePerCardAndSurviveStateRestoration() {
        bonds.items = listOf(settledBond(1, "ROR0101"), settledBond(2, "ROR0303"))
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent(screenContent())
        waitFor(hasText("ROR0101"))
        togglePayouts("ROR0101", R.string.bond_show_payouts)
        assertNoPayoutRows(cardTexts("ROR0303"))

        restorationTester.emulateSavedInstanceStateRestore()

        waitFor(hasText("ROR0101"))
        assertPayoutRows(cardTexts("ROR0101"))
        assertNoPayoutRows(cardTexts("ROR0303"))
    }

    /** Both redemptions belong to one bond, so the bond id does not identify a card. */
    @Test
    fun closedCards_showPaidInterestAndExpandSeparately() {
        val first = closedRor(price = "100.00").copy(periods = settledBond(1, "ROR0909").periods)
        bonds.closedItems = listOf(first, first.copy(redemptionId = 2, series = "ROR0808"))
        openClosed(CLOSED_SERIES)

        assertRow(cardTexts(CLOSED_SERIES), R.string.bond_paid_interest, money("66.42"))
        assertNoPayoutRows(cardTexts(CLOSED_SERIES))
        togglePayouts(CLOSED_SERIES, R.string.bond_show_payouts)
        assertPayoutRows(cardTexts(CLOSED_SERIES))
        assertNoPayoutRows(cardTexts("ROR0808"))
    }

    @Test
    fun closedCards_markOnlyRedemptionAtMaturity() {
        bonds.closedItems = listOf(closedOf(1, "OTS0101", price = null), closedOf(2, "OTS0202"))
        openClosed("OTS0101")

        assertTrue(text(R.string.bond_redeemed_at_maturity) in cardTexts("OTS0101"))
        assertAbsent(cardTexts("OTS0202"), R.string.bond_redeemed_at_maturity)
    }

    // Corrections

    @Test
    fun closedCards_offerRateEditingOnlyWithEditablePeriods() {
        bonds.closedItems = listOf(
            closedRor(price = null, settled = false),
            closedRor(price = null, settled = false).copy(redemptionId = 2, id = 3, type = "TOS", series = "TOS0303")
        )
        openClosed(CLOSED_SERIES)

        assertEquals(listOf(text(R.string.bond_edit_rates)), cardButtons(CLOSED_SERIES))
        assertEquals(emptyList<String>(), cardButtons("TOS0303"))
    }

    @Test
    fun closedRatesForm_isFullScreenAndReturnsToClosedTabOnCancelAndBack() {
        openClosedRates(closedRor(price = "100.00"))

        composeRule.onNode(isDialog()).assertDoesNotExist()
        composeRule.onNode(hasScrollToNodeAction()).assertDoesNotExist()
        composeRule.onNode(inRatesForm(context.getString(R.string.bond_rates_title, CLOSED_SERIES))).assertExists()
        assertEquals(listOf("4", "", "4"), (1..3).map { rateText(it) })
        composeRule.onNode(inRatesForm(text(R.string.cancel))).performClick()
        composeRule.onNodeWithTag(BondTestTags.ClosedTab).assertIsSelected()

        showRates()
        closeSoftKeyboard()
        pressBack()
        composeRule.onNodeWithTag(BondTestTags.RatesForm).assertDoesNotExist()
        composeRule.onNodeWithTag(BondTestTags.ClosedTab).assertIsSelected()
        assertEquals(0, bonds.updateCalls.size)
    }

    @Test
    fun closedRates_areSavedReloadEverythingAndStayOnClosedTab() {
        openClosedRates(closedRor(price = "100.00"))
        typeRate(2, "3,75")
        val bondLoads = bonds.loads
        val closedLoads = bonds.closedLoads
        val accountLoads = accounts.loads
        confirmRates()

        waitFor(hasText(text(R.string.success_bond_rates)))
        composeRule.onNodeWithTag(BondTestTags.RatesForm).assertDoesNotExist()
        composeRule.waitUntil(TIMEOUT) {
            bonds.loads > bondLoads && bonds.closedLoads > closedLoads && accounts.loads > accountLoads
        }
        composeRule.onNodeWithTag(BondTestTags.ClosedTab).assertIsSelected()
        assertEquals(listOf(CLOSED_ID to ratesRequest(2 to "3.75")), bonds.updateCalls.toList())

        composeRule.onNodeWithTag(BondTestTags.ActiveTab).performClick()
        composeRule.onNodeWithText(CLOSED_SERIES).assertDoesNotExist()
    }

    /** The reload is held, so only the response of the update can change the list. */
    @Test
    fun rates_bondClosedByTheUpdateIsNotShownAsActive() {
        bonds.maturesOnUpdate = true
        openRates()
        val gate = CompletableDeferred<Unit>().also { bonds.loadGate = it }
        typeRate(3, "3,75")
        confirmRates()

        waitFor(hasText(text(R.string.success_bond_rates)))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(BondTestTags.ActiveTab).assertIsSelected()
        composeRule.onNodeWithText(ROR_SERIES).assertDoesNotExist()
        gate.complete(Unit)
    }

    @Test
    fun closedRatesForm_staysOpenAfterReload() {
        val owner = resumedOwner()
        openClosedRates(closedRor(price = "100.00"), owner)
        typeRate(2, "3,75")
        val bondLoads = bonds.loads
        val closedLoads = bonds.closedLoads

        resumeAgain(owner)
        composeRule.waitUntil(TIMEOUT) { bonds.loads > bondLoads && bonds.closedLoads > closedLoads }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(BondTestTags.RatesForm).assertExists()
        assertEquals("3,75", rateText(2))
    }

    @Test
    fun closedRatesForm_survivesRestorationWhenActiveBondsLoadFirst() {
        bonds.closedItems = listOf(closedRor(price = "100.00"))
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent(screenContent())
        showClosed()
        waitFor(hasText(CLOSED_SERIES))
        showRates()
        typeRate(2, "3,75")
        closeSoftKeyboard()
        val gate = CompletableDeferred<Unit>().also { bonds.closedGate = it }
        val bondLoads = bonds.loads

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitUntil(TIMEOUT) { bonds.loads > bondLoads }
        composeRule.waitForIdle()
        gate.complete(Unit)

        waitFor(hasTestTag(BondTestTags.RatesForm))
        assertEquals("3,75", rateText(2))
    }

    /** The closed list arrives first, so the bond is never missing from both lists. */
    @Test
    fun ratesForm_staysOpenWithErrorWhenBondMovesToClosedList() {
        openRates()
        typeRate(3, "3,75")
        bonds.items = emptyList()
        bonds.closedItems = listOf(closedRor(price = null, settled = false).copy(id = ROR_ID, series = ROR_SERIES))
        bonds.updateFailure = bondError("Try later")
        val gate = CompletableDeferred<Unit>().also { bonds.loadGate = it }
        val bondLoads = bonds.loads
        val closedLoads = bonds.closedLoads
        confirmRates()
        composeRule.waitUntil(TIMEOUT) { bonds.loads > bondLoads && bonds.closedLoads > closedLoads }
        composeRule.waitForIdle()
        gate.complete(Unit)
        composeRule.waitForIdle()

        waitForDisplayed(inRatesForm(context.getString(R.string.error_bond_rates, "Try later")))
    }

    @Test
    fun closedCardRateButton_isDisabledWhileAMutationIsPending() {
        val gate = CompletableDeferred<Unit>().also { bonds.redeemGate = it }
        bonds.redeemFailure = bondError("Try later")
        bonds.closedItems = listOf(closedRor(price = "100.00"))
        val owner = resumedOwner()
        openRedeem(owner = owner)
        fillRedeem("1", "100")
        confirmRedeem()
        composeRule.waitUntil(TIMEOUT) { bonds.redeemCalls.isNotEmpty() }
        // Without its active bond the redeem form is gone while the request is still pending.
        bonds.items = emptyList()
        resumeAgain(owner)
        waitFor(hasTestTag(BondTestTags.ClosedTab))
        showClosed()
        waitFor(hasText(CLOSED_SERIES))

        composeRule.onNode(ratesButton()).assertIsNotEnabled()
        gate.complete(Unit)
        waitFor(ratesButton() and isEnabled())
    }

    @Test
    fun settledRateChange_warnsBeforeSendingAndDismissKeepsForm() {
        openRates(rorBondWithSettledFirstPeriod())
        typeRate(1, "4,5")
        closeSoftKeyboard()
        confirmRates()

        waitFor(inDialog(text(R.string.bond_booked_change_title)))
        composeRule.onNode(inDialog(text(R.string.bond_booked_change_text))).assertExists()
        composeRule.onNode(hasTestTag(BondTestTags.RatesWarningConfirm) and hasText(text(R.string.save)))
            .assertExists()
        assertEquals(0, bonds.updateCalls.size)

        composeRule.onNode(inDialog(text(R.string.cancel)) and hasClickAction()).performClick()
        composeRule.onNode(isDialog()).assertDoesNotExist()
        composeRule.onNodeWithTag(BondTestTags.RatesForm).assertExists()
        assertEquals("4,5", rateText(1))
        assertEquals(0, bonds.updateCalls.size)
    }

    @Test
    fun settledRateChange_isSentOnceAfterDoubleConfirm() {
        val gate = CompletableDeferred<Unit>().also { bonds.updateGate = it }
        openRates(rorBondWithSettledFirstPeriod())
        typeRate(1, "4,5")
        closeSoftKeyboard()
        confirmRates()
        waitFor(hasTestTag(BondTestTags.RatesWarningConfirm))
        composeRule.onNodeWithTag(BondTestTags.RatesWarningConfirm).clickTwiceBeforeRecomposition()

        composeRule.waitUntil(TIMEOUT) { bonds.updateCalls.isNotEmpty() }
        gate.complete(Unit)
        waitFor(hasText(text(R.string.success_bond_rates)))
        assertEquals(listOf(ROR_ID to ratesRequest(1 to "4.5")), bonds.updateCalls.toList())
    }

    @Test
    fun missingRateOfUnsettledPeriod_isSentWithoutWarning() {
        openRates(rorBondWithSettledFirstPeriod())
        typeRate(3, "3,75")
        confirmRates()

        waitFor(hasText(text(R.string.success_bond_rates)))
        composeRule.onNode(isDialog()).assertDoesNotExist()
        assertEquals(listOf(ROR_ID to ratesRequest(3 to "3.75")), bonds.updateCalls.toList())
    }

    @Test
    fun lastRateChangeAfterBookedMaturity_warnsBeforeSending() {
        openClosedRates(closedRor(price = null))
        typeRate(3, "4,5")
        closeSoftKeyboard()
        confirmRates()

        waitFor(inDialog(text(R.string.bond_booked_change_title)))
        assertEquals(0, bonds.updateCalls.size)
        composeRule.onNodeWithTag(BondTestTags.RatesWarningConfirm).performClick()
        waitFor(hasText(text(R.string.success_bond_rates)))
        assertEquals(listOf(CLOSED_ID to ratesRequest(3 to "4.5")), bonds.updateCalls.toList())
    }

    /** Only a redemption without a price is the booked maturity. */
    @Test
    fun lastRateChangeAfterEarlyRedemption_isSentWithoutWarning() {
        openClosedRates(closedRor(price = "100.00"))
        typeRate(3, "4,5")
        confirmRates()

        waitFor(hasText(text(R.string.success_bond_rates)))
        composeRule.onNode(isDialog()).assertDoesNotExist()
        assertEquals(listOf(CLOSED_ID to ratesRequest(3 to "4.5")), bonds.updateCalls.toList())
    }

    // Rate sources

    @Test
    fun card_showsSourceOfCurrentPeriodRightAfterItsRate() {
        val sources = listOf(
            "OTS0101" to "MANUAL",
            "OTS0202" to "NBP",
            "OTS0303" to "GUS",
            "OTS0404" to "OTHER"
        )
        bonds.items = sources.mapIndexed { index, (series, source) -> sourcedBond(index + 1L, series, source) }
        openList("OTS0101")

        val shown = listOf(
            text(R.string.bond_rate_source_manual),
            text(R.string.bond_rate_source_nbp),
            text(R.string.bond_rate_source_gus),
            "OTHER"
        )
        assertEquals(listOf("ręczna", "NBP", "GUS", "OTHER"), shown)
        assertEquals("Źródło oprocentowania", text(R.string.bond_rate_source))
        sources.map { it.first }.zip(shown).forEach { (series, source) ->
            val texts = cardTexts(series)
            assertRow(texts, R.string.bond_rate_source, source)
            assertEquals(
                "$texts",
                texts.indexOf(text(R.string.bond_current_rate)) + 2,
                texts.indexOf(text(R.string.bond_rate_source))
            )
        }
    }

    /** The source of an earlier period must not stand in for the current one. */
    @Test
    fun card_hasNoSourceRowWithoutSourceOrCurrentPeriod() {
        val matured = periodOf(1, today.minusMonths(3), today, "3.00").copy(rateSource = "NBP")
        bonds.items = listOf(sourcedBond(1, "OTS0101", null), bondOf(2, "OTS0202", listOf(matured)))
        openList("OTS0101")

        assertAbsent(cardTexts("OTS0101"), R.string.bond_rate_source)
        assertAbsent(cardTexts("OTS0202"), R.string.bond_rate_source)
    }

    @Test
    fun ratesForm_showsSavedSourceUnderEachFieldWhichHasOne() {
        val bond = rorBond()
        val sources = listOf("MANUAL", "NBP", "OTHER", null)
        openRates(
            bond.copy(periods = bond.periods.mapIndexed { i, p -> p.copy(rateSource = sources.getOrNull(i)) })
        )

        assertSourceCaptions()
        // Typing does not change what is saved.
        typeRate(2, "4,25")
        typeRate(4, "3,75")
        closeSoftKeyboard()
        assertSourceCaptions()
    }

    @Test
    fun closedRatesForm_showsSavedSources() {
        val bond = closedRor(price = "100.00")
        openClosedRates(
            bond.copy(periods = bond.periods.map { if (it.number == 1) it.copy(rateSource = "GUS") else it })
        )

        val caption = sourceCaption(text(R.string.bond_rate_source_gus))
        composeRule.onNode(inRatesForm(caption)).assertExists()
        assertEquals(1, sourceCaptionCount())
    }

    /** The first period has ended with another source; the second one is current. */
    private fun sourcedBond(id: Long, series: String, source: String?) = bondOf(
        id,
        series,
        listOf(
            periodOf(1, today.minusMonths(2), today.minusMonths(1), "3.00").copy(rateSource = "EARLIER"),
            periodOf(2, today.minusMonths(1), today.plusMonths(1), "3.00").copy(rateSource = source)
        )
    )

    private fun sourceCaption(source: String) = context.getString(R.string.bond_rate_source_caption, source)

    private fun sourceCaptionCount(): Int = composeRule.onAllNodes(
        hasText(sourceCaption(""), substring = true) and hasAnyAncestor(hasTestTag(BondTestTags.RatesForm))
    ).fetchSemanticsNodes().size

    /** Periods 1-3 of the open form have a source, period 4 has none. */
    private fun assertSourceCaptions() {
        assertEquals("Źródło: X", sourceCaption("X"))
        val shown = listOf(text(R.string.bond_rate_source_manual), text(R.string.bond_rate_source_nbp), "OTHER")
        assertEquals(shown.size, sourceCaptionCount())
        // Positions, unlike bounds, are not clipped by the scrolled area.
        fun y(matcher: SemanticsMatcher) = composeRule.onNode(matcher).fetchSemanticsNode().positionInRoot.y
        shown.forEachIndexed { index, source ->
            val caption = y(inRatesForm(sourceCaption(source)))
            val above = y(hasTestTag(BondTestTags.rateField(index + 1)))
            val below = y(hasTestTag(BondTestTags.rateField(index + 2)))
            assertTrue("$source at $caption is not between $above and $below", caption > above && caption < below)
        }
    }

    // Deleting

    @Test
    fun deleteStrings_haveExactPolishTexts() {
        assertEquals("Usuń", text(R.string.bond_delete))
        assertEquals("Usunąć obligacje X?", context.getString(R.string.bond_delete_title, "X"))
        assertEquals("Usuń na stałe", text(R.string.bond_delete_confirm))
        assertEquals(
            "Na konto B wróci A. Usunięcia nie można cofnąć.",
            context.getString(R.string.bond_delete_returns, "A", "B")
        )
        assertEquals(
            "Zakup nie pobrał pieniędzy z konta, więc saldo się nie zmieni. Usunięcia nie można cofnąć.",
            text(R.string.bond_delete_no_return)
        )
        assertEquals("Obligacje zostały usunięte", text(R.string.success_bond_deleted))
        assertEquals("Nie udało się usunąć obligacji: X", context.getString(R.string.error_bond_delete, "X"))
    }

    /** Past periods and missing rates do not block deleting, only redemptions and settlements do. */
    @Test
    fun deleteButton_isOfferedOnlyWithAllBondsAndNoSettledPeriod() {
        val history = listOf(
            periodOf(1, today.minusMonths(2), today.minusMonths(1), "3.00"),
            periodOf(2, today.minusMonths(1), today.plusMonths(1), null)
        )
        bonds.items = listOf(
            bondOf(1, "OTS0101", history).copy(missingRates = listOf(1)),
            bondOf(2, "OTS0202", quantity = 2).copy(purchasedQuantity = 3),
            settledBond(3, "ROR0303")
        )
        openList("OTS0101")

        val delete = text(R.string.bond_delete)
        assertTrue(delete in cardButtons("OTS0101"))
        assertFalse(delete in cardButtons("OTS0202"))
        assertFalse(delete in cardButtons("ROR0303"))
    }

    @Test
    fun deleteButton_isDisabledWhileAnotherMutationIsPending() {
        val gate = CompletableDeferred<Unit>().also { bonds.redeemGate = it }
        bonds.redeemFailure = bondError("Try later")
        bonds.items = listOf(bondOf(1, "OTS0101"), bondOf(2, "OTS0202"))
        val owner = resumedOwner()
        openScreen(owner)
        waitFor(hasText("OTS0101"))
        showRedeem("OTS0101")
        fillRedeem("1", "100")
        confirmRedeem()
        composeRule.waitUntil(TIMEOUT) { bonds.redeemCalls.isNotEmpty() }
        // Without its bond the redeem form is gone while the request is still pending.
        bonds.items = listOf(bondOf(2, "OTS0202"))
        resumeAgain(owner)
        waitFor(hasText("OTS0202"))

        expand("OTS0202")
        composeRule.onNode(deleteButton("OTS0202")).assertIsNotEnabled()
        gate.complete(Unit)
        waitFor(deleteButton("OTS0202") and isEnabled())
    }

    @Test
    fun deleteDialog_tellsHowMuchReturnsToTheAccount() {
        bonds.items = listOf(bondOf(1, "OTS0101", price = "99.90").copy(deductedFromAccount = true))
        openDelete("OTS0101")

        val returns = context.getString(R.string.bond_delete_returns, money("299.70"), "Main")
        composeRule.onNode(inDialog(context.getString(R.string.bond_delete_title, "OTS0101"))).assertExists()
        composeRule.onNode(inDialog(returns)).assertExists()
        composeRule.onNode(inDialog(text(R.string.bond_delete_no_return))).assertDoesNotExist()
        composeRule.onNode(
            hasTestTag(BondTestTags.DeleteConfirm) and hasText(text(R.string.bond_delete_confirm))
        ).assertIsEnabled()
        composeRule.onNode(inDialog(text(R.string.cancel)) and hasClickAction()).assertExists()
        assertEquals(0, bonds.deleteCalls.size)
    }

    @Test
    fun deleteDialog_saysThatBalanceStaysWhenPurchaseWasNotDeducted() {
        bonds.items = listOf(bondOf(1, "OTS0101", price = "99.90"))
        openDelete("OTS0101")

        composeRule.onNode(inDialog(text(R.string.bond_delete_no_return))).assertExists()
        composeRule.onNode(inDialog(context.getString(R.string.bond_delete_returns, money("299.70"), "Main")))
            .assertDoesNotExist()
    }

    @Test
    fun deleteDialog_dismissSendsNothing() {
        bonds.items = listOf(bondOf(1, "OTS0101"))
        openDelete("OTS0101")

        composeRule.onNode(inDialog(text(R.string.cancel)) and hasClickAction()).performClick()

        composeRule.onNode(isDialog()).assertDoesNotExist()
        composeRule.onNodeWithText("OTS0101").assertExists()
        assertEquals(0, bonds.deleteCalls.size)
    }

    /** The bonds are not loaded yet right after the restoration, which must not close the dialog. */
    @Test
    fun deleteDialog_survivesStateRestoration() {
        bonds.items = listOf(bondOf(1, "OTS0101"), bondOf(2, "OTS0202"))
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent(screenContent())
        waitFor(hasText("OTS0101"))
        showDelete("OTS0202")
        val gate = CompletableDeferred<Unit>().also { bonds.loadGate = it }
        val bondLoads = bonds.loads

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitUntil(TIMEOUT) { bonds.loads > bondLoads }
        composeRule.waitForIdle()
        gate.complete(Unit)

        waitFor(inDialog(context.getString(R.string.bond_delete_title, "OTS0202")))
        confirmDelete()
        waitFor(hasText(text(R.string.success_bond_deleted)))
        assertEquals(listOf(2L), bonds.deleteCalls.toList())
    }

    @Test
    fun delete_isSentOnceForTwoTapsBeforeRecomposition() {
        val gate = CompletableDeferred<Unit>().also { bonds.deleteGate = it }
        bonds.items = listOf(bondOf(1, "OTS0101"))
        openDelete("OTS0101")
        composeRule.onNodeWithTag(BondTestTags.DeleteConfirm).clickTwiceBeforeRecomposition()

        composeRule.waitUntil(TIMEOUT) { bonds.deleteCalls.isNotEmpty() }
        gate.complete(Unit)
        waitFor(hasText(text(R.string.success_bond_deleted)))
        assertEquals(listOf(1L), bonds.deleteCalls.toList())
    }

    @Test
    fun deleteSuccess_closesDialogReloadsEverythingAndRemovesTheBond() {
        bonds.items = listOf(bondOf(1, "OTS0101"))
        openDelete("OTS0101")
        val bondLoads = bonds.loads
        val closedLoads = bonds.closedLoads
        val accountLoads = accounts.loads
        confirmDelete()

        waitFor(hasText(text(R.string.success_bond_deleted)))
        composeRule.waitUntil(TIMEOUT) {
            bonds.loads > bondLoads && bonds.closedLoads > closedLoads && accounts.loads > accountLoads
        }
        composeRule.onNode(isDialog()).assertDoesNotExist()
        waitFor(hasText(text(R.string.bonds_empty)))
        composeRule.onNodeWithText("OTS0101").assertDoesNotExist()
        assertEquals(listOf(1L), bonds.deleteCalls.toList())
    }

    @Test
    fun deleteError_isShownAndReloadsEverything() {
        bonds.items = listOf(bondOf(1, "OTS0101"))
        bonds.deleteFailure = bondError("Account does not exist")
        openDelete("OTS0101")
        val bondLoads = bonds.loads
        val closedLoads = bonds.closedLoads
        val accountLoads = accounts.loads
        confirmDelete()

        waitFor(hasText(context.getString(R.string.error_bond_delete, "Account does not exist")))
        composeRule.waitUntil(TIMEOUT) {
            bonds.loads > bondLoads && bonds.closedLoads > closedLoads && accounts.loads > accountLoads
        }
        composeRule.onNodeWithText("OTS0101").assertExists()
        assertEquals(listOf(1L), bonds.deleteCalls.toList())
    }

    @Test
    fun deleteError_isShownWhenBondIsGoneAfterReload() {
        bonds.items = listOf(bondOf(1, "OTS0101"))
        openDelete("OTS0101")
        bonds.items = emptyList()
        bonds.deleteFailure = bondError("Bond does not exist")
        confirmDelete()

        waitFor(hasText(text(R.string.bonds_empty)))
        composeRule.onNode(isDialog()).assertDoesNotExist()
        waitForDisplayed(hasText(context.getString(R.string.error_bond_delete, "Bond does not exist")))
    }

    @Test
    fun deleteDialog_closesWhenBondDisappears() {
        assertDeleteDialogClosesAfterReload { emptyList() }
    }

    @Test
    fun deleteDialog_closesWhenSomeBondsAreRedeemed() {
        assertDeleteDialogClosesAfterReload { listOf(it.copy(quantity = 2)) }
    }

    @Test
    fun deleteDialog_closesWhenAPeriodGetsSettled() {
        assertDeleteDialogClosesAfterReload { listOf(settledBond(1, "OTS0101")) }
    }

    // Request keys

    @Test
    fun purchase_sendsOneKeyOnEveryRetryOfTheOpenForm() {
        openForm()
        fillForm()

        bonds.createFailure = bondError("Try later")
        save()
        waitFor(inForm(context.getString(R.string.error_bond_create, "Try later")))

        bonds.createFailure = null
        bonds.createException = SocketTimeoutException("timeout")
        save()
        waitFor(inForm(context.getString(R.string.error_bond_create, "timeout")))

        bonds.createException = null
        bonds.createFailure = bondError(KEY_USED)
        bonds.failureStatus = 409
        val bondLoads = bonds.loads
        val accountLoads = accounts.loads
        save()
        waitFor(inForm(context.getString(R.string.error_bond_create, KEY_USED)))
        composeRule.waitUntil(TIMEOUT) { bonds.loads > bondLoads && accounts.loads > accountLoads }

        // Neither the conflict nor corrected values replace the key.
        bonds.createFailure = null
        type(R.string.bond_quantity, "4")
        closeSoftKeyboard()
        save()
        waitFor(hasText(text(R.string.success_bond_created)))

        assertEquals(listOf(3, 3, 3, 4), bonds.createCalls.map { it.quantity })
        assertSameUuid(4, bonds.createKeys)
    }

    @Test
    fun purchase_keepsKeyWhenRecreatedWhileTheRequestIsPending() {
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent(screenContent())
        showForm()
        fillForm()
        val gate = CompletableDeferred<Unit>().also { bonds.createGate = it }
        save()
        composeRule.waitUntil(TIMEOUT) { bonds.createKeys.size == 1 }

        restorationTester.emulateSavedInstanceStateRestore()

        waitFor(hasTestTag(BondTestTags.Form))
        save()
        composeRule.waitUntil(TIMEOUT) { bonds.createKeys.size == 2 }
        gate.complete(Unit)
        waitFor(hasText(text(R.string.success_bond_created)))
        assertSameUuid(2, bonds.createKeys)
    }

    @Test
    fun purchase_keepsKeyWhenListsLoadSlowlyAfterRecreation() {
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent(screenContent())
        showForm()
        fillForm()
        val createGate = CompletableDeferred<Unit>().also { bonds.createGate = it }
        save()
        composeRule.waitUntil(TIMEOUT) { bonds.createKeys.size == 1 }

        restoreWithSlowLists(restorationTester)

        waitFor(hasTestTag(BondTestTags.Form))
        save()
        composeRule.waitUntil(TIMEOUT) { bonds.createKeys.size == 2 }
        createGate.complete(Unit)
        waitFor(hasText(text(R.string.success_bond_created)))
        assertSameUuid(2, bonds.createKeys)
    }

    @Test
    fun purchase_usesNewKeyAfterCancelBackAndSuccess() {
        openForm()
        bonds.createFailure = bondError("Try later")
        fillAndFail()
        composeRule.onNode(inForm(text(R.string.cancel))).performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithTag(BondTestTags.Form).assertDoesNotExist()

        reopenForm()
        fillAndFail()
        pressBack()
        composeRule.onNodeWithTag(BondTestTags.Form).assertDoesNotExist()

        reopenForm()
        bonds.createFailure = null
        fillForm()
        save()
        composeRule.waitUntil(TIMEOUT) { bonds.createKeys.size == 3 }
        waitFor(hasText(CREATED_SERIES))

        reopenForm()
        fillForm()
        save()
        composeRule.waitUntil(TIMEOUT) { bonds.createKeys.size == 4 }

        assertDifferent(bonds.createKeys.toList())
    }

    @Test
    fun redemption_sendsOneKeyOnEveryRetryOfTheOpenForm() {
        openRedeem(oldBond(quantity = 5))
        fillRedeem("2", "100,81")

        bonds.redeemFailure = bondError("Try later")
        failRedeem("Try later")

        bonds.redeemFailure = null
        bonds.redeemException = SocketTimeoutException("timeout")
        failRedeem("timeout")

        bonds.redeemException = null
        bonds.redeemFailure = bondError(KEY_USED)
        bonds.failureStatus = 409
        val bondLoads = bonds.loads
        val closedLoads = bonds.closedLoads
        val accountLoads = accounts.loads
        failRedeem(KEY_USED)
        composeRule.waitUntil(TIMEOUT) {
            bonds.loads > bondLoads && bonds.closedLoads > closedLoads && accounts.loads > accountLoads
        }

        // Neither the conflict nor corrected values replace the key.
        bonds.redeemFailure = null
        fillRedeem("1", "100")
        confirmRedeem()
        waitFor(hasText(context.getString(R.string.success_bond_redeemed, money("100"))))

        assertEquals(listOf(2, 2, 2, 1), bonds.redeemCalls.map { it.second.quantity })
        assertSameUuid(4, bonds.redeemKeys)
    }

    @Test
    fun redemption_keepsKeyWhenRecreatedWhileTheRequestIsPending() {
        bonds.items = listOf(oldBond(quantity = 5))
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent(screenContent())
        waitFor(hasText("OTS0101"))
        showRedeem("OTS0101")
        fillRedeem("2", "100")
        val gate = CompletableDeferred<Unit>().also { bonds.redeemGate = it }
        confirmRedeem()
        composeRule.waitUntil(TIMEOUT) { bonds.redeemKeys.size == 1 }

        restorationTester.emulateSavedInstanceStateRestore()

        waitFor(hasTestTag(BondTestTags.RedeemForm))
        waitForSavingUnblocked()
        confirmRedeem()
        composeRule.waitUntil(TIMEOUT) { bonds.redeemKeys.size == 2 }
        gate.complete(Unit)
        waitFor(hasText(context.getString(R.string.success_bond_redeemed, money("200"))))
        assertSameUuid(2, bonds.redeemKeys)
    }

    /** The form cannot be shown before its bond is loaded again, and it may be recreated once more meanwhile. */
    @Test
    fun redemption_keepsKeyWhenListsLoadSlowlyAfterRecreation() {
        bonds.items = listOf(oldBond(quantity = 5))
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent(screenContent())
        waitFor(hasText("OTS0101"))
        showRedeem("OTS0101")
        fillRedeem("2", "100")
        val redeemGate = CompletableDeferred<Unit>().also { bonds.redeemGate = it }
        confirmRedeem()
        composeRule.waitUntil(TIMEOUT) { bonds.redeemKeys.size == 1 }

        restoreWithSlowLists(restorationTester, restores = 2)

        waitFor(hasTestTag(BondTestTags.RedeemForm))
        waitForSavingUnblocked()
        confirmRedeem()
        composeRule.waitUntil(TIMEOUT) { bonds.redeemKeys.size == 2 }
        redeemGate.complete(Unit)
        waitFor(hasText(context.getString(R.string.success_bond_redeemed, money("200"))))
        assertSameUuid(2, bonds.redeemKeys)
    }

    @Test
    fun redemption_usesNewKeyAfterCancelBackAndSuccess() {
        openRedeem(oldBond(quantity = 5))
        bonds.redeemFailure = bondError("Try later")
        fillRedeem("1", "100")
        failRedeem("Try later")
        cancelRedeem()

        showRedeem("OTS0101")
        fillRedeem("1", "100")
        failRedeem("Try later")
        pressBack()
        composeRule.onNodeWithTag(BondTestTags.RedeemForm).assertDoesNotExist()

        bonds.redeemFailure = null
        showRedeem("OTS0101")
        fillRedeem("1", "100")
        confirmRedeem()
        waitFor(hasText(context.getString(R.string.bond_summary, 4, money("400.00"))))

        showRedeem("OTS0101")
        fillRedeem("1", "100")
        composeRule.onNodeWithTag(BondTestTags.RedeemConfirm).performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitUntil(TIMEOUT) { bonds.redeemKeys.size == 4 }

        assertDifferent(bonds.redeemKeys.toList())
    }

    @Test
    fun purchaseAndRedemptionForms_useDifferentKeys() {
        bonds.items = listOf(bondOf(1, "OTS0101"), bondOf(2, "OTS0202"))
        openList("OTS0101")
        bonds.createFailure = bondError("Try later")
        reopenForm()
        fillAndFail()
        pressBack()

        bonds.redeemFailure = bondError("Try later")
        listOf("OTS0101", "OTS0202").forEach {
            showRedeem(it)
            fillRedeem("1", "100")
            failRedeem("Try later")
            cancelRedeem()
        }

        assertDifferent(bonds.createKeys.toList() + bonds.redeemKeys.toList())
        assertEquals(3, bonds.createKeys.size + bonds.redeemKeys.size)
    }

    /** A snackbar may cover the add button, so it is not tapped. */
    private fun reopenForm() {
        composeRule.onNodeWithContentDescription(text(R.string.add_action))
            .performSemanticsAction(SemanticsActions.OnClick)
        waitFor(hasTestTag(BondTestTags.Form))
    }

    private fun fillAndFail() {
        fillForm()
        save()
        waitFor(inForm(context.getString(R.string.error_bond_create, "Try later")))
        composeRule.waitForIdle()
    }

    /** Confirms the redeem form and waits until it can be sent again. */
    private fun failRedeem(message: String) {
        confirmRedeem()
        waitFor(inRedeemForm(context.getString(R.string.error_bond_redeem, message)))
        waitForSavingUnblocked()
    }

    /** Recreates the screen and holds the bonds and accounts until the recreation is over. */
    private fun restoreWithSlowLists(restorationTester: StateRestorationTester, restores: Int = 1) {
        val bondGate = CompletableDeferred<Unit>().also { bonds.loadGate = it }
        val accountGate = CompletableDeferred<Unit>().also { accounts.gate = it }
        repeat(restores) {
            val bondLoads = bonds.loads
            val accountLoads = accounts.loads
            restorationTester.emulateSavedInstanceStateRestore()
            composeRule.waitUntil(TIMEOUT) { bonds.loads > bondLoads && accounts.loads > accountLoads }
            composeRule.waitForIdle()
        }
        bondGate.complete(Unit)
        accountGate.complete(Unit)
        composeRule.waitForIdle()
    }

    private fun assertSameUuid(count: Int, keys: List<String>) {
        assertEquals("$keys", count, keys.size)
        assertEquals("$keys", 1, keys.distinct().size)
        assertEquals(keys.first(), UUID.fromString(keys.first()).toString())
    }

    private fun assertDifferent(keys: List<String>) {
        assertEquals("$keys", keys.size, keys.distinct().size)
        keys.forEach { assertEquals(it, UUID.fromString(it).toString()) }
    }

    private fun assertDeleteDialogClosesAfterReload(reloaded: (BondDetails) -> List<BondDetails>) {
        val bond = bondOf(1, "OTS0101")
        bonds.items = listOf(bond)
        val owner = resumedOwner()
        openDelete("OTS0101", owner)

        bonds.items = reloaded(bond)
        resumeAgain(owner)

        composeRule.waitUntil(TIMEOUT) { composeRule.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        assertEquals(0, bonds.deleteCalls.size)
    }

    private fun openDelete(series: String, owner: LifecycleOwner? = null) {
        openScreen(owner)
        waitFor(hasText(series))
        expand(series)
        waitFor(hasText("Main"))
        showDelete(series)
    }

    private fun deleteButton(series: String): SemanticsMatcher =
        hasText(text(R.string.bond_delete)) and hasClickAction() and hasAnySibling(hasText(series))

    private fun showDelete(series: String) {
        expand(series)
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(deleteButton(series))
        composeRule.onNode(deleteButton(series)).performScrollTo().performClick()
        waitFor(hasTestTag(BondTestTags.DeleteConfirm))
    }

    private fun confirmDelete() {
        composeRule.onNodeWithTag(BondTestTags.DeleteConfirm).performClick()
    }

    private fun openClosedRates(bond: ClosedBond, owner: LifecycleOwner? = null) {
        bonds.closedItems = listOf(bond)
        openScreen(owner)
        showClosed()
        waitFor(hasText(bond.series))
        waitFor(hasText("Main"))
        showRates()
    }

    private fun togglePayouts(series: String, label: Int) {
        expand(series)
        val button = hasText(text(label)) and hasClickAction() and hasAnySibling(hasText(series))
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(button)
        composeRule.onNode(button).performScrollTo().performClick()
        composeRule.waitForIdle()
    }

    /** The two settled periods of [settledBond], each as label, net amount and details. */
    private fun assertPayoutRows(cardTexts: List<String>) {
        listOf(
            listOf(payoutLabel(1), money("26.73"), payoutDetails("33.00", "6.27")),
            listOf(payoutLabel(2), money("39.69"), payoutDetails("49.00", "9.31"))
        ).forEach { row ->
            assertTrue("$row not in $cardTexts", Collections.indexOfSubList(cardTexts, row) >= 0)
        }
        assertFalse(payoutLabel(3) in cardTexts)
        assertTrue(text(R.string.bond_hide_payouts) in cardTexts)
    }

    private fun assertNoPayoutRows(cardTexts: List<String>) {
        assertFalse("$cardTexts", payoutLabel(1) in cardTexts)
        assertFalse("$cardTexts", payoutLabel(2) in cardTexts)
    }

    private fun payoutLabel(number: Int) = context.getString(
        R.string.bond_payout_period,
        number,
        polishDate(today.minusMonths(3L - number))
    )

    private fun payoutDetails(gross: String, tax: String) =
        context.getString(R.string.bond_payout_details, money(gross), money(tax))

    private fun inDialog(value: String): SemanticsMatcher = hasText(value) and hasAnyAncestor(isDialog())

    private fun assertFormClosedWithoutSending() {
        waitFor(hasText(text(R.string.bonds_empty)))
        composeRule.onNodeWithTag(BondTestTags.Form).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(text(R.string.add_action)).assertIsDisplayed()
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
        composeRule.setContent(screenContent(owner))
    }

    private fun screenContent(owner: LifecycleOwner? = null, fontScale: Float? = null): @Composable () -> Unit {
        val bondViewModel = BondViewModel(BondRepository(bonds))
        val accountViewModel = AccountViewModel(AccountRepository(accounts))
        return {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalLifecycleOwner provides (owner ?: LocalLifecycleOwner.current),
                LocalDensity provides Density(density.density, fontScale ?: density.fontScale)
            ) {
                MaterialTheme { BondScreen(bondViewModel, accountViewModel) }
            }
        }
    }

    private fun resumedOwner() = TestLifecycleOwner().also {
        composeRule.runOnUiThread { it.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME) }
    }

    /** The screen goes to the background and comes back. */
    private fun resumeAgain(owner: TestLifecycleOwner) {
        composeRule.runOnUiThread {
            owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
    }

    private fun openList(firstSeries: String) {
        openScreen()
        waitFor(hasText(firstSeries))
    }

    private fun openRates(bond: BondDetails = rorBond(), owner: LifecycleOwner? = null) {
        bonds.items = listOf(bond)
        openScreen(owner)
        waitFor(hasText(bond.series))
        expand(bond.series)
        // The account name is on the card, which is gone once the form is open.
        waitFor(hasText("Main"))
        showRates()
    }

    /** Only the beginning of the fields of [dorBond] fits on the screen. */
    private fun assertLongFormIsAtTop() {
        composeRule.onNodeWithTag(BondTestTags.rateField(1)).assertIsDisplayed()
        composeRule.onNodeWithTag(BondTestTags.rateField(24)).assertIsNotDisplayed()
    }

    /** Reachable means not even partly cut off by the scrolled area. */
    private fun assertRateFieldIsFullyDisplayed(period: Int) {
        val field = composeRule.onNodeWithTag(BondTestTags.rateField(period)).assertIsDisplayed().fetchSemanticsNode()
        assertEquals("Visible height of period $period", field.size.height.toFloat(), field.boundsInRoot.height, 1f)
    }

    private fun ratesButton(): SemanticsMatcher = hasText(text(R.string.bond_edit_rates)) and hasClickAction()

    private fun scrollToRatesButton() {
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(ratesButton())
        composeRule.onNode(ratesButton()).performScrollTo()
    }

    private fun showRates() {
        scrollToRatesButton()
        composeRule.onNode(ratesButton()).performClick()
        waitFor(hasTestTag(BondTestTags.RatesForm))
    }

    private fun typeRate(period: Int, value: String) {
        composeRule.onNodeWithTag(BondTestTags.rateField(period)).performScrollTo().performTextReplacement(value)
    }

    private fun rateText(period: Int): String =
        composeRule.onNodeWithTag(BondTestTags.rateField(period))
            .fetchSemanticsNode().config[SemanticsProperties.EditableText].text

    private fun confirmRates() {
        composeRule.onNodeWithTag(BondTestTags.RatesConfirm).performClick()
    }

    private fun inRatesForm(value: String): SemanticsMatcher =
        hasText(value) and hasAnyAncestor(hasTestTag(BondTestTags.RatesForm))

    private fun openForm() {
        openScreen()
        showForm()
    }

    private fun showForm() {
        waitFor(hasText(text(R.string.bonds_empty)))
        composeRule.onNodeWithContentDescription(text(R.string.add_action)).performClick()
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

    // Not hasSetTextAction(): a disabled text field has no such action in newer Compose.
    private fun field(label: Int): SemanticsMatcher =
        SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText) and inForm(text(label))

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

    /** Opens the details of an active card. A card without the button, or already open, is left as it is. */
    private fun expand(series: String) {
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(series))
        if (composeRule.onAllNodes(detailsButton(series, SHOW_DETAILS)).fetchSemanticsNodes().isNotEmpty()) {
            toggleDetails(series, SHOW_DETAILS)
        }
    }

    private fun detailsButton(series: String, label: String): SemanticsMatcher =
        hasText(label) and hasClickAction() and hasAnySibling(hasText(series))

    /** A snackbar may cover the button, so it is not tapped. */
    private fun toggleDetails(series: String, label: String) {
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(series))
        composeRule.onNode(detailsButton(series, label)).performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
    }

    private val detailLabels = intArrayOf(
        R.string.deposit_account, R.string.bond_purchase_price, R.string.bond_purchase_date,
        R.string.bond_current_rate, R.string.bond_margin, R.string.bond_fee, R.string.bond_accrued,
        R.string.bond_if_redeemed_today, R.string.bond_edit_rates, R.string.bond_redeem, R.string.bond_delete
    )

    /** All texts of one card in display order. Each Card is a semantics node of its own. */
    private fun cardTexts(series: String): List<String> = textsOf(cardNode(series))

    /** The texts of a card without opening its details first. */
    private fun collapsedTexts(series: String): List<String> = textsOf(shownCardNode(series))

    private fun cardNode(series: String): SemanticsNode {
        expand(series)
        return shownCardNode(series)
    }

    private fun shownCardNode(series: String): SemanticsNode {
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(series))
        return composeRule.onNodeWithText(series).fetchSemanticsNode().parent!!
    }

    /** Texts of everything clickable on one card. */
    private fun cardButtons(series: String): List<String> = buttonsOf(cardNode(series))

    private fun buttonsOf(node: SemanticsNode): List<String> =
        if (node.config.contains(SemanticsActions.OnClick)) {
            listOf(textsOf(node).joinToString())
        } else {
            node.children.flatMap { buttonsOf(it) }
        }

    private fun textsOf(node: SemanticsNode): List<String> =
        node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
            node.children.flatMap { textsOf(it) }

    private fun assertRow(cardTexts: List<String>, label: Int, value: String) {
        val index = cardTexts.indexOf(text(label))
        assertTrue("${text(label)} not in $cardTexts", index >= 0)
        assertEquals(text(label), value, cardTexts.getOrNull(index + 1))
    }

    private fun assertAbsent(cardTexts: List<String>, vararg labels: Int) {
        labels.map { text(it) }.forEach { assertFalse("$it in $cardTexts", it in cardTexts) }
    }

    private fun assertRedemption(
        cardTexts: List<String>,
        deduction: String,
        grossProfit: String,
        tax: String,
        netProfit: String,
        payout: String
    ) {
        assertTrue(text(R.string.bond_if_redeemed_today) in cardTexts)
        assertRow(cardTexts, R.string.bond_deduction, money(deduction))
        assertRow(cardTexts, R.string.bond_gross_profit, money(grossProfit))
        assertRow(cardTexts, R.string.deposit_tax, money(tax))
        assertRow(cardTexts, R.string.deposit_net_interest, money(netProfit))
        assertRow(cardTexts, R.string.bond_payout, money(payout))
    }

    /** The given titles that are laid out now, from top to bottom. */
    private fun titlesFromTop(vararg titles: String): List<String> =
        titles.flatMap { title ->
            composeRule.onAllNodes(hasText(title)).fetchSemanticsNodes()
                .filter { it.layoutInfo.isPlaced }
                .map { title to it.positionInRoot.y }
        }.sortedBy { it.second }.map { it.first }

    private fun topOf(matcher: SemanticsMatcher): Float =
        composeRule.onNode(matcher).fetchSemanticsNode().boundsInRoot.top

    private fun waitFor(matcher: SemanticsMatcher) {
        composeRule.waitUntil(TIMEOUT) { composeRule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun waitForDisplayed(matcher: SemanticsMatcher) {
        waitFor(matcher)
        composeRule.onNode(matcher).assertIsDisplayed()
    }

    private fun showClosed() {
        composeRule.onNodeWithTag(BondTestTags.ClosedTab).performClick()
    }

    private fun openClosed(firstSeries: String) {
        openScreen()
        showClosed()
        waitFor(hasText(firstSeries))
    }

    /** Recorded 30 days ago, so there is a range of redemption dates to choose from. */
    private fun oldBond(quantity: Int = 3): BondDetails =
        bondOf(1, "OTS0101", quantity = quantity).copy(recordedDate = today.minusDays(30).toString())

    /** Still active although its maturity date has passed. */
    private fun maturedBond(): BondDetails =
        bondOf(1, "OTS0101", listOf(periodOf(1, today.minusMonths(3), today.minusDays(3), "3.00")))
            .copy(recordedDate = today.minusDays(30).toString())

    private fun openRedeem(bond: BondDetails = bondOf(1, "OTS0101"), owner: LifecycleOwner? = null) {
        bonds.items = listOf(bond)
        openScreen(owner)
        waitFor(hasText(bond.series))
        showRedeem(bond.series)
    }

    private fun showRedeem(series: String) {
        expand(series)
        val button = hasText(text(R.string.bond_redeem)) and hasClickAction() and hasAnySibling(hasText(series))
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(button)
        // A snackbar may cover the button, so it is not tapped.
        composeRule.onNode(button).performScrollTo().assertIsEnabled()
            .performSemanticsAction(SemanticsActions.OnClick)
        waitFor(hasTestTag(BondTestTags.RedeemForm))
    }

    private fun typeRedeem(tag: String, value: String) {
        composeRule.onNodeWithTag(tag).performScrollTo().performTextReplacement(value)
    }

    private fun fillRedeem(quantity: String, price: String) {
        typeRedeem(BondTestTags.RedeemQuantity, quantity)
        typeRedeem(BondTestTags.RedeemPrice, price)
        closeSoftKeyboard()
    }

    private fun fieldText(tag: String): String =
        composeRule.onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsProperties.EditableText].text

    private fun confirmRedeem() {
        composeRule.onNodeWithTag(BondTestTags.RedeemConfirm).performClick()
    }

    /** Works no matter whether the button is inside the scrolled part of the form. */
    private fun reload() {
        composeRule.onNode(inRedeemForm(text(R.string.bond_reload)) and hasClickAction() and isEnabled())
            .performSemanticsAction(SemanticsActions.OnClick)
    }

    /** A snackbar may cover the button, so it is not tapped. */
    private fun cancelRedeem() {
        composeRule.onNode(inRedeemForm(text(R.string.cancel)) and isEnabled())
            .performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun assertSavingBlocked() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(BondTestTags.RedeemConfirm).assertIsNotEnabled()
        composeRule.onNode(inRedeemForm(text(R.string.bond_redeem_check_closed))).assertExists()
    }

    private fun waitForSavingUnblocked() {
        waitFor(hasTestTag(BondTestTags.RedeemConfirm) and isEnabled())
    }

    private fun assertNoRedeemAmount() {
        composeRule.onNode(inRedeemForm(text(R.string.bond_redeem_amount))).assertDoesNotExist()
    }

    private fun inRedeemForm(value: String): SemanticsMatcher =
        hasText(value) and hasAnyAncestor(hasTestTag(BondTestTags.RedeemForm))

    /** Returns the earliest and the latest date the picker allows. */
    private fun pickRedemptionDate(date: LocalDate): Pair<LocalDate, LocalDate> {
        composeRule.onNode(inRedeemForm(text(R.string.deposit_today)) and hasClickAction())
            .performScrollTo()
            .performClick()
        var limits = 0L to 0L
        onView(isAssignableFrom(DatePicker::class.java)).perform(object : ViewAction {
            override fun getConstraints(): Matcher<View> = isAssignableFrom(DatePicker::class.java)
            override fun getDescription(): String = "pick $date"
            override fun perform(uiController: UiController, view: View) {
                val picker = view as DatePicker
                limits = picker.minDate to picker.maxDate
                picker.updateDate(date.year, date.monthValue - 1, date.dayOfMonth)
                uiController.loopMainThreadUntilIdle()
            }
        })
        onView(withId(android.R.id.button1)).perform(click())
        return limits.first.toLocalDate() to limits.second.toLocalDate()
    }

    private fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()

    private fun text(id: Int) = context.getString(id)

    /** A date of the server, as the screen shows it. */
    private fun day(date: String) = polishDate(LocalDate.parse(date))

    private fun money(value: String) = formatMoney(BigDecimal(value))

    private fun percent(value: String) = context.getString(R.string.bond_percent, formatPercent(BigDecimal(value)))

    private companion object {
        const val TIMEOUT = 5_000L
        const val KEY_USED = "Idempotency-Key was already used for a different request"
    }
}

private const val SHOW_DETAILS = "Pokaż szczegóły"
private const val HIDE_DETAILS = "Ukryj szczegóły"
private const val CREATED_SERIES = "NEW0136"
private const val ROR_SERIES = "ROR0202"
private const val ROR_ID = 2L
private const val CLOSED_SERIES = "ROR0909"
private const val CLOSED_ID = 9L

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
    fee: String? = null,
    valuation: BondValuation = valuationOf(
        redemption = redemptionOf().takeIf { LocalDate.parse(periods.last().endDate) > LocalDate.now() }
    )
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
    periods = periods,
    valuation = valuation
)

private fun valuationOf(
    accrued: String = "4.00",
    current: String = "304.00",
    estimated: Boolean = false,
    redemption: BondRedemption? = redemptionOf()
) = BondValuation(LocalDate.now().toString(), BigDecimal(accrued), BigDecimal(current), estimated, redemption)

private fun redemptionOf(
    deduction: String = "3.00",
    grossProfit: String = "1.00",
    tax: String = "0.19",
    netProfit: String = "0.81",
    payout: String = "300.81",
    available: Boolean = true
) = BondRedemption(
    available = available,
    deduction = BigDecimal(deduction),
    grossProfit = BigDecimal(grossProfit),
    tax = BigDecimal(tax),
    netProfit = BigDecimal(netProfit),
    payout = BigDecimal(payout)
)

/** Periods 1-4 are editable: the fourth starts on the last allowed day, the fifth one day later. */
private fun rorBond(): BondDetails {
    val today = LocalDate.now()
    val lastEditableStart = YearMonth.from(today).plusMonths(1).atEndOfMonth()
    return bondOf(
        id = ROR_ID,
        series = ROR_SERIES,
        periods = listOf(
            periodOf(1, today.minusMonths(2), today.minusMonths(1), "4.0000"),
            periodOf(2, today.minusMonths(1), today, "4.1000"),
            periodOf(3, today, lastEditableStart, null),
            periodOf(4, lastEditableStart, lastEditableStart.plusDays(1), null),
            periodOf(5, lastEditableStart.plusDays(1), lastEditableStart.plusMonths(1), null)
        ),
        margin = "0.50",
        fee = "0.50"
    )
}

/** All 24 monthly periods are editable, because the last one starts today. */
private fun dorBond(): BondDetails {
    val purchase = LocalDate.now().minusMonths(23)
    return bondOf(
        id = 4,
        series = "DOR0404",
        periods = (1..24).map {
            periodOf(it, purchase.plusMonths(it - 1L), purchase.plusMonths(it.toLong()), "4.0000")
        },
        margin = "0.50",
        fee = "0.70"
    )
}

/** An early redemption by default. A null [price] stands for a redemption at maturity. */
private fun closedOf(
    redemptionId: Long,
    series: String,
    quantity: Int = 4,
    accountId: Int = 2,
    price: String? = "100.81",
    payout: String = "403.24",
    netProfit: String = "3.24",
    grossInterest: String? = null,
    tax: String? = null,
    redemptionDate: String = LocalDate.now().toString()
) = ClosedBond(
    redemptionId = redemptionId,
    id = redemptionId,
    accountId = accountId,
    type = series.take(3),
    series = series,
    quantity = quantity,
    nominalValue = BigDecimal(quantity * 100),
    purchasedQuantity = 10,
    purchasePrice = BigDecimal("99.90"),
    purchaseDate = LocalDate.now().minusMonths(3).toString(),
    maturityDate = LocalDate.now().plusMonths(9).toString(),
    recordedDate = LocalDate.now().minusMonths(3).toString(),
    margin = null,
    earlyRedemptionFee = null,
    periods = emptyList(),
    redemptionDate = redemptionDate,
    price = price?.let { BigDecimal(it) },
    payout = BigDecimal(payout),
    netProfit = BigDecimal(netProfit),
    grossInterest = grossInterest?.let { BigDecimal(it) },
    tax = tax?.let { BigDecimal(it) }
)

/** Periods 1 and 2 are settled with the dates shown by payoutLabel, period 3 is not. */
private fun settledBond(id: Long, series: String): BondDetails {
    val today = LocalDate.now()
    fun settled(number: Int, gross: String, tax: String, net: String) = periodOf(
        number, today.minusMonths(4L - number), today.minusMonths(3L - number), "4.00"
    ).copy(
        settlement = BondSettlement(
            today.minusMonths(3L - number).toString(), BigDecimal(gross), BigDecimal(tax), BigDecimal(net)
        )
    )
    return bondOf(
        id,
        series,
        listOf(
            settled(1, "33.00", "6.27", "26.73"),
            settled(2, "49.00", "9.31", "39.69"),
            periodOf(3, today.minusMonths(1), today.plusMonths(1), "4.00")
        ),
        margin = "0.50"
    )
}

private fun rorBondWithSettledFirstPeriod(): BondDetails {
    val bond = rorBond()
    val first = bond.periods.first()
    val settlement =
        BondSettlement(first.endDate, BigDecimal("1.00"), BigDecimal("0.19"), BigDecimal("0.81"))
    return bond.copy(periods = listOf(first.copy(settlement = settlement)) + bond.periods.drop(1))
}

/**
 * A matured monthly bond: period 1 is settled (unless [settled] is false), period 2 has no rate and period 3
 * is the last one. A null [price] stands for a redemption at maturity.
 */
private fun closedRor(price: String?, settled: Boolean = true): ClosedBond {
    val today = LocalDate.now()
    val first = periodOf(1, today.minusMonths(3), today.minusMonths(2), "4.00")
    val settlement =
        BondSettlement(first.endDate, BigDecimal("1.00"), BigDecimal("0.19"), BigDecimal("0.81"))
    return closedOf(1, CLOSED_SERIES, price = price).copy(
        id = CLOSED_ID,
        margin = BigDecimal("0.50"),
        periods = listOf(
            first.copy(settlement = settlement.takeIf { settled }),
            periodOf(2, today.minusMonths(2), today.minusMonths(1), null),
            periodOf(3, today.minusMonths(1), today.minusDays(3), "4.00")
        )
    )
}

private fun ratesRequest(vararg rates: Pair<Int, String>) =
    UpdateBondRatesRequest(rates.map { BondRate(it.first, BigDecimal(it.second)) })

/** A monthly bond recorded long ago, with one paid period. */
private fun paidBond(paymentDate: LocalDate, recordedDate: LocalDate = LocalDate.now().minusDays(60)): BondDetails {
    val today = LocalDate.now()
    val periods = listOf(
        periodOf(1, today.minusDays(60), paymentDate, "4.00").copy(paymentDate = paymentDate.toString()),
        periodOf(2, paymentDate, today.plusDays(60), "4.00").copy(paymentDate = today.plusDays(60).toString())
    )
    return bondOf(1, "ROR0101", periods, quantity = 10).copy(recordedDate = recordedDate.toString())
}

private fun bondError(message: String) = """{"code":"BAD_REQUEST","message":"$message"}"""

private fun <T> failedResponse(body: String, status: Int = 400): Response<T> =
    Response.error(status, ResponseBody.create(null, body))

private class TestLifecycleOwner : LifecycleOwner {
    val registry = LifecycleRegistry(this)

    override val lifecycle: Lifecycle get() = registry
}

private class FakeBonds : BondApiHelper {
    val createCalls = CopyOnWriteArrayList<CreateBondRequest>()
    val createKeys = CopyOnWriteArrayList<String>()
    val redeemKeys = CopyOnWriteArrayList<String>()

    /** Thrown instead of an answer, like a timeout. */
    @Volatile var createException: Exception? = null
    @Volatile var redeemException: Exception? = null

    /** Status of createFailure and redeemFailure. */
    @Volatile var failureStatus = 400

    /** As the server does, a repeated key returns the saved object and saves nothing. */
    private val createdByKey = ConcurrentHashMap<String, BondDetails>()
    private val redeemedByKey = ConcurrentHashMap<String, ClosedBond>()
    val updateCalls = CopyOnWriteArrayList<Pair<Long, UpdateBondRatesRequest>>()

    @Volatile var items = emptyList<BondDetails>()
    @Volatile var loads = 0
    @Volatile var loadFailure: String? = null
    @Volatile var createFailure: String? = null
    @Volatile var updateFailure: String? = null

    /** Valuation of the bond returned by a rate update. Unchanged when null. */
    @Volatile var valuationAfterUpdate: BondValuation? = null

    /** A rate update books the maturity: the bond moves to the closed list and is returned with quantity 0. */
    @Volatile var maturesOnUpdate = false

    /** Hold the requests until completed. */
    @Volatile var loadGate: CompletableDeferred<Unit>? = null
    @Volatile var createGate: CompletableDeferred<Unit>? = null
    @Volatile var updateGate: CompletableDeferred<Unit>? = null

    val redeemCalls = CopyOnWriteArrayList<Pair<Long, RedeemBondRequest>>()
    @Volatile var closedItems = emptyList<ClosedBond>()
    @Volatile var closedLoads = 0
    @Volatile var closedFailure: String? = null
    @Volatile var redeemFailure: String? = null

    /** Each load waits for the gate which was set when it started. */
    @Volatile var closedGate: CompletableDeferred<Unit>? = null
    @Volatile var redeemGate: CompletableDeferred<Unit>? = null

    val deleteCalls = CopyOnWriteArrayList<Long>()
    @Volatile var deleteFailure: String? = null
    @Volatile var deleteGate: CompletableDeferred<Unit>? = null

    override suspend fun deleteBond(id: Long): Response<Unit> {
        deleteCalls += id
        deleteGate?.await()
        deleteFailure?.let { return failedResponse(it) }
        items = items.filterNot { it.id == id }
        return Response.success(Unit)
    }

    override suspend fun getClosedBonds(): Response<List<ClosedBond>> {
        val gate = closedGate
        closedLoads += 1
        gate?.await()
        return closedFailure?.let { failedResponse(it) } ?: Response.success(closedItems)
    }

    override suspend fun redeemBond(
        id: Long,
        request: RedeemBondRequest,
        requestKey: String
    ): Response<ClosedBond> {
        redeemKeys += requestKey
        redeemCalls += id to request
        redeemGate?.await()
        redeemException?.let { throw it }
        redeemFailure?.let { return failedResponse(it, failureStatus) }
        redeemedByKey[requestKey]?.let { return Response.success(it) }
        val bond = items.first { it.id == id }
        val payout = request.price.multiply(BigDecimal(request.quantity))
        val closed = closedOf(100, bond.series, quantity = request.quantity, price = request.price.toPlainString())
            .copy(id = id, accountId = bond.accountId, payout = payout)
        val left = bond.quantity - request.quantity
        items = items.mapNotNull {
            when {
                it.id != id -> it
                left > 0 -> it.copy(quantity = left, nominalValue = BigDecimal(left * 100))
                else -> null
            }
        }
        closedItems = listOf(closed) + closedItems
        redeemedByKey[requestKey] = closed
        return Response.success(closed)
    }

    override suspend fun getBonds(): Response<List<BondDetails>> {
        loads += 1
        loadGate?.await()
        return loadFailure?.let { failedResponse(it) } ?: Response.success(items)
    }

    override suspend fun createBond(request: CreateBondRequest, requestKey: String): Response<BondDetails> {
        createKeys += requestKey
        createCalls += request
        createGate?.await()
        createException?.let { throw it }
        createFailure?.let { return failedResponse(it, failureStatus) }
        createdByKey[requestKey]?.let { return Response.success(it) }
        val bond = bondOf(50, CREATED_SERIES, accountId = request.accountId, quantity = request.quantity)
        // Another key after an earlier success must not duplicate the id, which is the key of the list.
        items = items.filterNot { it.id == bond.id } + bond
        createdByKey[requestKey] = bond
        return Response.success(bond)
    }

    override suspend fun updateRates(id: Long, request: UpdateBondRatesRequest): Response<BondDetails> {
        updateCalls += id to request
        updateGate?.await()
        updateFailure?.let { return failedResponse(it) }
        val rates = request.rates.associate { it.number to it.annualRate }
        fun List<BondPeriod>.withRates() = map { it.copy(annualRate = rates[it.number] ?: it.annualRate) }
        val bond = items.firstOrNull { it.id == id }
        if (bond == null) {
            closedItems = closedItems.map { if (it.id == id) it.copy(periods = it.periods.withRates()) else it }
            val closed = closedItems.first { it.id == id }
            return Response.success(bondOf(id, closed.series, closed.periods, quantity = 0))
        }
        val updated = bond.copy(
            periods = bond.periods.withRates(),
            valuation = valuationAfterUpdate ?: bond.valuation
        )
        if (maturesOnUpdate) {
            items = items.filterNot { it.id == id }
            closedItems = listOf(closedOf(100, bond.series, price = null).copy(id = id, periods = updated.periods))
            return Response.success(updated.copy(quantity = 0, nominalValue = BigDecimal("0.00")))
        }
        items = items.map { if (it.id == id) updated else it }
        return Response.success(updated)
    }
}

private class FakeBondAccounts : AccountApiHelper {
    @Volatile var loads = 0
    @Volatile var failure: String? = null
    @Volatile var mainName = "Main"

    /** Holds the loads until completed. */
    @Volatile var gate: CompletableDeferred<Unit>? = null

    /** Not in name order, because the form has to sort them. */
    override suspend fun getAccounts(): Response<List<Account>> {
        loads += 1
        gate?.await()
        failure?.let { return failedResponse(it) }
        return Response.success(
            listOf(
                Account(7, "Savings", BigDecimal("500.00"), BigDecimal.ZERO, BigDecimal.ZERO),
                Account(2, mainName, BigDecimal("20000.00"), BigDecimal.ZERO, BigDecimal.ZERO)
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
