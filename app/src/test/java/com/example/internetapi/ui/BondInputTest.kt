package com.example.internetapi.ui

import com.example.internetapi.R
import com.example.internetapi.models.BondType
import com.example.internetapi.models.CreateBondRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    private fun request(form: BondForm): CreateBondRequest =
        (form.toRequest(today) as DepositInput.Valid).value

    private fun assertInvalid(message: Int, form: BondForm) {
        assertEquals(form.toString(), DepositInput.Invalid(message), form.toRequest(today))
    }
}
