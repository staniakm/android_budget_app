package com.example.internetapi.ui

import com.example.internetapi.R
import com.example.internetapi.models.BondDetails
import com.example.internetapi.models.BondPeriod
import com.example.internetapi.models.BondRate
import com.example.internetapi.models.BondSettlement
import com.example.internetapi.models.BondType
import com.example.internetapi.models.BondValuation
import com.example.internetapi.models.ClosedBond
import com.example.internetapi.models.CreateBondRequest
import com.example.internetapi.models.RedeemBondRequest
import com.example.internetapi.models.UpdateBondRatesRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class BondInputTest {

    private val today = LocalDate.of(2026, 12, 26)
    private val valid = BondForm(
        accountId = 2,
        type = BondType.COI,
        quantity = "1 000",
        purchasePrice = "99,90",
        firstPeriodRate = "4,75",
        margin = "1,50",
        earlyRedemptionFee = "2,00",
        purchaseDate = null,
        deductFromAccount = false
    )
    private val invalidQuantities =
        listOf("", " ", "0", "-1", "1.0", "1,5", "1e3", "abc", "1000001", "4294967297", "99999999999999999999")
    private val invalidPrices = listOf("", " ", "0", "0,00", "-1", "100,01", "99,900", "x")

    /** Periods 1-4 are editable today, period 5 is not. */
    private val savedBond = BondDetails(
        id = 7,
        accountId = 2,
        type = "ROR",
        series = "ROR1027",
        quantity = 100,
        nominalValue = BigDecimal("10000.00"),
        purchasePrice = BigDecimal("100.00"),
        purchaseDate = "2026-10-15",
        maturityDate = "2027-10-15",
        recordedDate = "2026-10-15",
        margin = BigDecimal("1.5000"),
        earlyRedemptionFee = BigDecimal("0.50"),
        periods = listOf(
            BondPeriod(1, "2026-10-15", "2026-11-15", BigDecimal("4.1000")),
            BondPeriod(2, "2026-11-15", "2026-12-15", BigDecimal("4.2500")),
            BondPeriod(3, "2026-12-15", "2027-01-15", null),
            BondPeriod(4, "2027-01-15", "2027-02-15", null),
            BondPeriod(5, "2027-02-15", "2027-03-15", null)
        ),
        valuation = BondValuation("2026-12-26", BigDecimal("12.00"), BigDecimal("10012.00"), true, null)
    )

    @Test
    fun validForm_buildsRequest() {
        val expected = CreateBondRequest(
            accountId = 2,
            type = BondType.COI,
            quantity = 1000,
            purchasePrice = BigDecimal("99.90"),
            firstPeriodRate = BigDecimal("4.75"),
            margin = BigDecimal("1.50"),
            earlyRedemptionFee = BigDecimal("2.00"),
            purchaseDate = null,
            deductFromAccount = false
        )

        assertEquals(DepositInput.Valid(expected), valid.toRequest(today))
    }

    @Test
    fun enabledDeduction_isSentExplicitly() {
        assertEquals(true, request(valid.copy(deductFromAccount = true)).deductFromAccount)
    }

    @Test
    fun purchaseDate_acceptsPastAndTodayInIsoFormat() {
        assertEquals("2026-03-05", request(valid.copy(purchaseDate = LocalDate.of(2026, 3, 5))).purchaseDate)
        assertEquals("2026-12-26", request(valid.copy(purchaseDate = today)).purchaseDate)
    }

    @Test
    fun invalidFields_areRejected() {
        invalidQuantities.forEach {
            assertInvalid(R.string.error_bond_quantity, valid.copy(quantity = it))
        }
        invalidPrices.forEach {
            assertInvalid(R.string.error_bond_purchase_price, valid.copy(purchasePrice = it))
        }
        val invalidPercents = listOf("", " ", "-1", "100,0001", "1,23456", "x")
        invalidPercents.forEach {
            assertInvalid(R.string.error_deposit_rate, valid.copy(firstPeriodRate = it))
        }
        invalidPercents.forEach {
            assertInvalid(R.string.error_bond_margin, valid.copy(margin = it))
        }
        listOf("", " ", "-1", "100,01", "1,234", "x").forEach {
            assertInvalid(R.string.error_bond_fee, valid.copy(earlyRedemptionFee = it))
        }
    }

    @Test
    fun numericLimits_areAcceptedWithoutRounding() {
        listOf("1" to 1, "1000000" to 1_000_000).forEach { (text, expected) ->
            assertEquals(expected, request(valid.copy(quantity = text)).quantity)
        }
        listOf("0,01" to "0.01", "100" to "100").forEach { (text, expected) ->
            assertEquals(BigDecimal(expected), request(valid.copy(purchasePrice = text)).purchasePrice)
        }
        listOf("0" to "0", "100" to "100", "5,1234" to "5.1234").forEach { (text, expected) ->
            val result = request(valid.copy(firstPeriodRate = text, margin = text))
            assertEquals(BigDecimal(expected), result.firstPeriodRate)
            assertEquals(BigDecimal(expected), result.margin)
        }
        listOf("0" to "0", "100" to "100", "0,25" to "0.25").forEach { (text, expected) ->
            assertEquals(BigDecimal(expected), request(valid.copy(earlyRedemptionFee = text)).earlyRedemptionFee)
        }
    }

    @Test
    fun validation_reportsFirstFailureInFormOrder() {
        var form = BondForm(
            accountId = null,
            type = null,
            quantity = "x",
            purchasePrice = "x",
            firstPeriodRate = "x",
            margin = "x",
            earlyRedemptionFee = "x",
            purchaseDate = today.plusDays(1),
            deductFromAccount = true
        )

        assertInvalid(R.string.error_deposit_account, form)
        form = form.copy(accountId = 2)
        assertInvalid(R.string.error_bond_type, form)
        form = form.copy(type = BondType.EDO)
        assertInvalid(R.string.error_bond_quantity, form)
        form = form.copy(quantity = "1")
        assertInvalid(R.string.error_bond_purchase_price, form)
        form = form.copy(purchasePrice = "100,00")
        assertInvalid(R.string.error_deposit_rate, form)
        form = form.copy(firstPeriodRate = "5")
        assertInvalid(R.string.error_bond_margin, form)
        form = form.copy(margin = "1")
        assertInvalid(R.string.error_bond_fee, form)
        form = form.copy(earlyRedemptionFee = "3")
        assertInvalid(R.string.error_bond_purchase_date, form)
    }

    @Test
    fun everyType_usesOnlyItsOwnFields() {
        val typesWithMargin = setOf("ROR", "DOR", "COI", "EDO", "ROS", "ROD")
        val typesWithFee = typesWithMargin + "TOS"
        assertEquals(typesWithFee + "OTS", BondType.values().map { it.name }.toSet())

        BondType.values().forEach { type ->
            val usesMargin = type.name in typesWithMargin
            val usesFee = type.name in typesWithFee

            // Unused fields hold invalid text, which must be ignored.
            val result = request(
                valid.copy(
                    type = type,
                    margin = if (usesMargin) "1,50" else "x",
                    earlyRedemptionFee = if (usesFee) "2,00" else "x"
                )
            )
            assertEquals(type, result.type)
            assertEquals(type.name, if (usesMargin) BigDecimal("1.50") else null, result.margin)
            assertEquals(type.name, if (usesFee) BigDecimal("2.00") else null, result.earlyRedemptionFee)

            // Valid text left over from another type must not be sent either.
            val leftover = request(valid.copy(type = type))
            assertEquals(type.name, result, leftover)

            if (usesMargin) assertInvalid(R.string.error_bond_margin, valid.copy(type = type, margin = ""))
            if (usesFee) assertInvalid(R.string.error_bond_fee, valid.copy(type = type, earlyRedemptionFee = ""))
        }
    }

    @Test
    fun purchaseAmount_isQuantityTimesPriceOrNullForInvalidText() {
        listOf(
            Triple("50", "99,90", "4995.00"),
            Triple(" 1 000 ", "100,00", "100000.00"),
            Triple("1", "0,01", "0.01"),
            Triple("1000000", "100", "100000000.00")
        ).forEach { (quantity, price, expected) ->
            // Only the value matters here, not the number of trailing zeros.
            assertEquals("$quantity x $price", BigDecimal(expected), bondPurchaseAmount(quantity, price)?.setScale(2))
        }
        invalidQuantities.forEach { assertNull(it, bondPurchaseAmount(it, "100")) }
        invalidPrices.forEach { assertNull(it, bondPurchaseAmount("1", it)) }
    }

    @Test
    fun ratesInput_sendsOnlyChangedRatesInPeriodOrder() {
        assertRates(
            listOf(1 to "5.1234", 3 to "4", 4 to "3.75"),
            mapOf(4 to "3,75", 3 to " 4 ", 2 to "4,25", 1 to "5,1234")
        )
    }

    @Test
    fun ratesInput_rejectsTextsWithoutAnyChange() {
        listOf(
            emptyMap<Int, String>(),
            mapOf(1 to "4,1", 2 to "4,2500"),
            mapOf(3 to "", 4 to " ")
        ).forEach { assertInvalidRates(R.string.error_bond_rates_unchanged, it) }
        assertEquals(
            DepositInput.Invalid(R.string.error_bond_rates_unchanged),
            bondRatesInput(savedBond.copy(type = "TOS"), today, mapOf(1 to "5"))
        )
    }

    @Test
    fun ratesInput_ignoresPeriodsThatCannotBeEditedYet() {
        assertInvalidRates(R.string.error_bond_rates_unchanged, mapOf(5 to "5", 99 to "5"))
        assertRates(listOf(3 to "4"), mapOf(3 to "4", 5 to "x"))
        assertRates(listOf(5 to "5"), mapOf(5 to "5"), LocalDate.of(2027, 1, 1))
    }

    @Test
    fun ratesInput_rejectsRemovedRate() {
        listOf("", " ").forEach {
            assertInvalidRates(R.string.error_bond_rate_removed, mapOf(1 to it))
        }
    }

    @Test
    fun ratesInput_checksRateLimits() {
        listOf("-1", "100,0001", "1,23456", "x").forEach {
            assertInvalidRates(R.string.error_deposit_rate, mapOf(1 to it))
            assertInvalidRates(R.string.error_deposit_rate, mapOf(3 to it))
        }
        assertRates(listOf(1 to "0", 3 to "100"), mapOf(1 to "0", 3 to "100"))
    }

    @Test
    fun ratesInput_checksMarginFromSecondPeriod() {
        listOf(2, 3).forEach {
            assertInvalidRates(R.string.error_bond_rate_below_margin, mapOf(it to "1,4999"))
        }
        assertRates(listOf(1 to "1.4999", 2 to "1.5", 3 to "1.5"), mapOf(1 to "1,4999", 2 to "1,5", 3 to "1,5"))
    }

    @Test
    fun ratesInput_reportsFirstFailureInPeriodOrder() {
        assertInvalidRates(R.string.error_deposit_rate, mapOf(3 to "1", 2 to "", 1 to "x"))
        assertInvalidRates(R.string.error_bond_rate_removed, mapOf(4 to "x", 3 to "1", 2 to "", 1 to "5"))
        assertInvalidRates(R.string.error_bond_rate_below_margin, mapOf(4 to "x", 3 to "1", 1 to "5"))
    }

    @Test
    fun ratesInputOfClosedBond_followsTheSameRules() {
        val closed = closedBond()

        assertEquals(
            DepositInput.Valid(
                UpdateBondRatesRequest(listOf(BondRate(1, BigDecimal("5")), BondRate(3, BigDecimal("3.75"))))
            ),
            bondRatesInput(closed, today, mapOf(3 to "3,75", 2 to "4,25", 1 to "5", 5 to "x"))
        )
        listOf(
            mapOf(1 to "4,1") to R.string.error_bond_rates_unchanged,
            mapOf(1 to "") to R.string.error_bond_rate_removed,
            mapOf(3 to "x") to R.string.error_deposit_rate,
            mapOf(3 to "1,4999") to R.string.error_bond_rate_below_margin
        ).forEach { (texts, message) ->
            assertEquals(texts.toString(), DepositInput.Invalid(message), bondRatesInput(closed, today, texts))
        }
    }

    // Booked amounts

    /** Period 1 is settled, periods 2 and 3 are not. Period 3 is the last one. */
    private val bookedPeriods = listOf(
        BondPeriod(
            1, "2026-10-15", "2026-11-15", BigDecimal("4.10"), "2026-11-16",
            BondSettlement("2026-11-16", BigDecimal("34.00"), BigDecimal("6.46"), BigDecimal("27.54"))
        ),
        BondPeriod(2, "2026-11-15", "2026-12-15", null),
        BondPeriod(3, "2026-12-15", "2027-01-15", null)
    )

    @Test
    fun changesBookedAmount_whenARateOfASettledPeriodChanges() {
        BondType.values().forEach {
            assertTrue(it.name, changes(it.name, listOf(1), maturityBooked = false))
            assertTrue(it.name, changes(it.name, listOf(2, 1), maturityBooked = false))
            assertTrue(it.name, changes(it.name, listOf(1), maturityBooked = true))
        }
    }

    @Test
    fun changesBookedAmount_notForUnsettledPeriodsBeforeMaturityIsBooked() {
        BondType.values().forEach {
            assertFalse(it.name, changes(it.name, listOf(2, 3), maturityBooked = false))
        }
    }

    @Test
    fun changesBookedAmount_forAnyRateOfCapitalizedBondWithBookedMaturity() {
        listOf("TOS", "EDO", "ROS", "ROD").forEach { type ->
            listOf(2, 3).forEach { assertTrue("$type $it", changes(type, listOf(it), maturityBooked = true)) }
            assertFalse(type, changes(type, emptyList(), maturityBooked = true))
        }
    }

    @Test
    fun changesBookedAmount_onlyForLastPeriodOfOtherBondWithBookedMaturity() {
        listOf("OTS", "ROR", "DOR", "COI").forEach {
            assertFalse(it, changes(it, listOf(2), maturityBooked = true))
            assertTrue(it, changes(it, listOf(3), maturityBooked = true))
            assertTrue(it, changes(it, listOf(2, 3), maturityBooked = true))
            assertFalse(it, changes(it, emptyList(), maturityBooked = true))
        }
    }

    // Early redemption

    @Test
    fun redeemForm_buildsRequestAndKeepsMissingDate() {
        assertRedeem(RedeemBondRequest(40, BigDecimal("99.70"), null), redeemForm("40", "99,70"))
        assertRedeem(RedeemBondRequest(40, BigDecimal("99.70"), null), redeemForm(" 40 ", "99.70"))
        assertRedeem(
            RedeemBondRequest(1, BigDecimal("100.81"), "2026-12-10"),
            redeemForm("1", "100,81", LocalDate.of(2026, 12, 10))
        )
        // A date equal to today is sent as chosen.
        assertRedeem(RedeemBondRequest(1, BigDecimal("100"), "2026-12-26"), redeemForm("1", "100", today))
    }

    @Test
    fun redeemForm_acceptsQuantityFromOneToRemaining() {
        listOf("1" to 1, "100" to 100).forEach { (text, quantity) ->
            assertRedeem(RedeemBondRequest(quantity, BigDecimal("100")), redeemForm(text, "100"))
        }
        listOf("", " ", "0", "-1", "1.0", "1,5", "1e3", "abc", "101", "4294967297", "99999999999999999999").forEach {
            assertInvalidRedeem(R.string.error_bond_redeem_quantity, redeemForm(it, "100"))
        }
        // Only the bonds which are left count, not all the bought ones.
        val partlyRedeemed = savedBond.copy(quantity = 60, purchasedQuantity = 100)
        assertInvalidRedeem(R.string.error_bond_redeem_quantity, redeemForm("61", "100"), partlyRedeemed)
        assertRedeem(RedeemBondRequest(60, BigDecimal("100")), redeemForm("60", "100"), partlyRedeemed)
    }

    @Test
    fun redeemForm_checksPrice() {
        listOf("0,01" to "0.01", "99.5" to "99.5", "100000" to "100000", "100000,00" to "100000.00").forEach {
            assertRedeem(RedeemBondRequest(1, BigDecimal(it.second)), redeemForm("1", it.first))
        }
        listOf("", " ", "0", "0,00", "-1", "100000,01", "99,900", "1e2", "x").forEach {
            assertInvalidRedeem(R.string.error_bond_redeem_price, redeemForm("1", it))
        }
    }

    @Test
    fun redeemForm_checksDate() {
        assertInvalidRedeem(R.string.error_bond_redeem_date_future, redeemForm("1", "100", today.plusDays(1)))
        // The bond of this test was recorded on 2026-10-15.
        assertInvalidRedeem(
            R.string.error_bond_redeem_date_recorded,
            redeemForm("1", "100", LocalDate.of(2026, 10, 14))
        )
        assertRedeem(
            RedeemBondRequest(1, BigDecimal("100"), "2026-10-15"),
            redeemForm("1", "100", LocalDate.of(2026, 10, 15))
        )
    }

    @Test
    fun redeemForm_requiresDateBeforeMaturity() {
        val waiting = savedBond.copy(maturityDate = "2026-12-20")

        assertRedeem(
            RedeemBondRequest(1, BigDecimal("100"), "2026-12-19"),
            redeemForm("1", "100", LocalDate.of(2026, 12, 19)),
            waiting
        )
        listOf(LocalDate.of(2026, 12, 20), today, null).forEach {
            assertInvalidRedeem(R.string.error_bond_redeem_matured, redeemForm("1", "100", it), waiting)
        }
        assertInvalidRedeem(
            R.string.error_bond_redeem_date_future,
            redeemForm("1", "100", today.plusDays(1)),
            waiting
        )
    }

    @Test
    fun redeemForm_reportsFirstFailureInFormOrder() {
        val tooLate = today.plusDays(1)

        assertInvalidRedeem(R.string.error_bond_redeem_quantity, redeemForm("x", "x", tooLate))
        assertInvalidRedeem(R.string.error_bond_redeem_price, redeemForm("1", "x", tooLate))
        assertInvalidRedeem(R.string.error_bond_redeem_date_future, redeemForm("1", "1", tooLate))
    }

    @Test
    fun redemptionAmount_isQuantityTimesPriceOrNullForInvalidText() {
        listOf(
            Triple("40", "99,70", "3988.00"),
            Triple(" 1 000 ", "100,81", "100810.00"),
            Triple("1", "0.01", "0.01"),
            Triple("3", "100000", "300000.00")
        ).forEach { (quantity, price, expected) ->
            assertEquals("$quantity x $price", BigDecimal(expected), bondRedemptionAmount(quantity, price)?.setScale(2))
        }
        listOf("", " ", "0", "-1", "1,5", "x").forEach { assertNull(it, bondRedemptionAmount(it, "100")) }
        listOf("", " ", "0", "-1", "100000,01", "1,234", "x").forEach { assertNull(it, bondRedemptionAmount("1", it)) }
    }

    @Test
    fun interestPaidSeparately_fromOneToSevenDaysAfterPayment() {
        val paid = BondPeriod(1, "2026-10-15", "2026-11-15", BigDecimal("4.10"), "2026-11-16")
        val bond = savedBond.copy(periods = listOf(paid))
        val payment = LocalDate.of(2026, 11, 16)

        mapOf(-1L to null, 0L to null, 1L to paid, 7L to paid, 8L to null).forEach { (days, expected) ->
            assertEquals("$days days", expected, interestPaidSeparately(bond, payment.plusDays(days)))
        }
    }

    @Test
    fun interestPaidSeparately_picksThePeriodOfTheRedemptionDate() {
        val first = BondPeriod(1, "2026-10-15", "2026-11-15", BigDecimal("4.10"), "2026-11-16")
        val second = BondPeriod(2, "2026-11-15", "2026-12-15", BigDecimal("4.25"), "2026-12-15")
        val bond = savedBond.copy(periods = listOf(first, second))

        assertEquals(first, interestPaidSeparately(bond, LocalDate.of(2026, 11, 18)))
        assertEquals(second, interestPaidSeparately(bond, LocalDate.of(2026, 12, 18)))
        assertNull(interestPaidSeparately(bond, LocalDate.of(2026, 12, 1)))
    }

    /** Interest paid before the bond was recorded is history, which the app never books. */
    @Test
    fun interestPaidSeparately_ignoresPaymentsBeforeRecordingAndPeriodsWithoutPaymentDate() {
        val period = BondPeriod(1, "2026-10-15", "2026-11-15", BigDecimal("4.10"), "2026-11-16")
        val bond = savedBond.copy(periods = listOf(period))
        val date = LocalDate.of(2026, 11, 18)

        assertNull(interestPaidSeparately(bond.copy(recordedDate = "2026-11-17"), date))
        assertEquals(period, interestPaidSeparately(bond.copy(recordedDate = "2026-11-16"), date))
        assertNull(interestPaidSeparately(bond.copy(periods = listOf(period.copy(paymentDate = null))), date))
    }

    private fun changes(type: String, numbers: List<Int>, maturityBooked: Boolean) = changesBookedAmount(
        type,
        bookedPeriods,
        numbers.map { BondRate(it, BigDecimal("5")) },
        maturityBooked
    )

    private fun closedBond() = with(savedBond) {
        ClosedBond(
            redemptionId = 1,
            id = id,
            accountId = accountId,
            type = type,
            series = series,
            quantity = quantity,
            nominalValue = nominalValue,
            purchasedQuantity = purchasedQuantity,
            purchasePrice = purchasePrice,
            purchaseDate = purchaseDate,
            maturityDate = maturityDate,
            recordedDate = recordedDate,
            margin = margin,
            earlyRedemptionFee = earlyRedemptionFee,
            periods = periods,
            redemptionDate = "2026-12-20",
            price = BigDecimal("100.00"),
            payout = BigDecimal("10000.00"),
            netProfit = BigDecimal("0.00"),
            grossInterest = null,
            tax = null
        )
    }

    private fun redeemForm(quantity: String, price: String, date: LocalDate? = null) =
        BondRedeemForm(quantity, price, date)

    private fun assertRedeem(expected: RedeemBondRequest, form: BondRedeemForm, bond: BondDetails = savedBond) {
        assertEquals(form.toString(), DepositInput.Valid(expected), form.toRequest(bond, today))
    }

    private fun assertInvalidRedeem(message: Int, form: BondRedeemForm, bond: BondDetails = savedBond) {
        assertEquals(form.toString(), DepositInput.Invalid(message), form.toRequest(bond, today))
    }

    private fun assertRates(expected: List<Pair<Int, String>>, texts: Map<Int, String>, date: LocalDate = today) {
        val request = UpdateBondRatesRequest(expected.map { (number, rate) -> BondRate(number, BigDecimal(rate)) })
        assertEquals(texts.toString(), DepositInput.Valid(request), bondRatesInput(savedBond, date, texts))
    }

    private fun assertInvalidRates(message: Int, texts: Map<Int, String>) {
        assertEquals(texts.toString(), DepositInput.Invalid(message), bondRatesInput(savedBond, today, texts))
    }

    private fun request(form: BondForm): CreateBondRequest =
        (form.toRequest(today) as DepositInput.Valid).value

    private fun assertInvalid(message: Int, form: BondForm) {
        assertEquals(form.toString(), DepositInput.Invalid(message), form.toRequest(today))
    }
}
