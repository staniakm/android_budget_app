package com.example.internetapi.ui

import com.example.internetapi.R
import com.example.internetapi.models.CloseDepositRequest
import com.example.internetapi.models.CreateDepositRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.util.Locale

class DepositInputTest {

    private val today = LocalDate.of(2026, 12, 26)
    private val valid = DepositForm(
        name = " Lokata ",
        accountId = 2,
        amount = "10 000,50",
        annualRate = "5,25",
        endDate = today.plusDays(1),
        startDate = null,
        autoRenew = true,
        earlyCloseInterestPercent = "",
        deductFromAccount = false
    )

    @Test
    fun validForm_buildsRequest() {
        val expected = CreateDepositRequest(
            name = "Lokata",
            accountId = 2,
            amount = BigDecimal("10000.50"),
            annualRate = BigDecimal("5.25"),
            endDate = "2026-12-27",
            startDate = null,
            autoRenew = true,
            earlyCloseInterestPercent = BigDecimal.ZERO,
            deductFromAccount = false
        )

        assertEquals(DepositInput.Valid(expected), valid.toRequest(today))
    }

    @Test
    fun startDate_isSentInIsoFormat() {
        val result = valid.copy(startDate = LocalDate.of(2026, 3, 5)).toRequest(today)

        assertEquals("2026-03-05", (result as DepositInput.Valid).value.startDate)
    }

    @Test
    fun invalidFields_areRejected() {
        assertInvalid(R.string.error_deposit_name, valid.copy(name = "  "))
        assertInvalid(R.string.error_deposit_name, valid.copy(name = "a".repeat(101)))
        assertInvalid(R.string.error_deposit_account, valid.copy(accountId = null))
        listOf("", "0", "-1", "1,234", "1.000,50", "1e5", "abc", "10000000000000").forEach {
            assertInvalid(R.string.error_deposit_amount, valid.copy(amount = it))
        }
        listOf("", "100,01", "1,23456", "-1").forEach {
            assertInvalid(R.string.error_deposit_rate, valid.copy(annualRate = it))
        }
        listOf("101", "1,234", "x").forEach {
            assertInvalid(R.string.error_deposit_early_percent, valid.copy(earlyCloseInterestPercent = it))
        }
        assertInvalid(R.string.error_deposit_start_date, valid.copy(startDate = today.plusDays(1)))
        assertInvalid(R.string.error_deposit_end_date, valid.copy(endDate = null))
        assertInvalid(R.string.error_deposit_end_date, valid.copy(endDate = today))
    }

    @Test
    fun boundaryValues_areAccepted() {
        val result = valid.copy(
            name = "a".repeat(100),
            annualRate = "0",
            earlyCloseInterestPercent = "100",
            startDate = today
        ).toRequest(today)

        assertEquals(DepositInput.Valid::class, result::class)
    }

    @Test
    fun numericLimits_areAcceptedWithoutRounding() {
        listOf("0,01" to "0.01", "9999999999999,99" to "9999999999999.99").forEach { (text, expected) ->
            val result = valid.copy(amount = text).toRequest(today)
            assertEquals(BigDecimal(expected), (result as DepositInput.Valid).value.amount)
        }
        listOf("100" to "100", "5,1234" to "5.1234").forEach { (text, expected) ->
            val result = valid.copy(annualRate = text).toRequest(today)
            assertEquals(BigDecimal(expected), (result as DepositInput.Valid).value.annualRate)
        }
        val result = valid.copy(earlyCloseInterestPercent = "33,33").toRequest(today)
        assertEquals(BigDecimal("33.33"), (result as DepositInput.Valid).value.earlyCloseInterestPercent)
    }

    @Test
    fun closeInput_rejectsValuesOutsideLimits() {
        listOf("-1", "10000000000000", "x").forEach {
            assertEquals(it, DepositInput.Invalid(R.string.error_deposit_gross_interest), closeDepositInput(it, ""))
        }
        listOf("-1", "1,234").forEach {
            assertEquals(it, DepositInput.Invalid(R.string.error_deposit_tax), closeDepositInput("5", it))
        }
    }

    @Test
    fun closeInput_acceptsMissingOrConsistentBankValues() {
        assertEquals(DepositInput.Valid(CloseDepositRequest()), closeDepositInput(" ", ""))
        assertEquals(
            DepositInput.Valid(CloseDepositRequest(BigDecimal("20.10"))),
            closeDepositInput("20,10", "")
        )
        assertEquals(
            DepositInput.Valid(CloseDepositRequest(BigDecimal("20"), BigDecimal("20.00"))),
            closeDepositInput("20", "20,00")
        )
        assertEquals(
            DepositInput.Valid(CloseDepositRequest(BigDecimal("0"))),
            closeDepositInput("0", "")
        )
    }

    @Test
    fun closeInput_rejectsInvalidBankValues() {
        assertEquals(DepositInput.Invalid(R.string.error_deposit_gross_interest), closeDepositInput("1,234", ""))
        assertEquals(DepositInput.Invalid(R.string.error_deposit_tax_without_interest), closeDepositInput("", "1"))
        assertEquals(DepositInput.Invalid(R.string.error_deposit_tax), closeDepositInput("5", "x"))
        assertEquals(DepositInput.Invalid(R.string.error_deposit_tax), closeDepositInput("5", "5,01"))
    }

    @Test
    fun formatPercent_dropsTrailingZeros() {
        assertEquals("5,25", formatPercent(BigDecimal("5.2500")))
        assertEquals("100", formatPercent(BigDecimal("100.00")))
        assertNull(parseDecimal("1,2,3", 2))
    }

    @Test
    fun formatPercent_usesACommaWhateverTheDefaultLocale() {
        val defaultLocale = Locale.getDefault()
        try {
            listOf(Locale.US, Locale.UK, Locale("pl", "PL"), Locale.GERMANY).forEach {
                Locale.setDefault(it)

                assertEquals("$it", "5,25", formatPercent(BigDecimal("5.2500")))
                assertEquals("$it", "0,0001", formatPercent(BigDecimal("0.0001")))
                // No grouping separator.
                assertEquals("$it", "1000,5", formatPercent(BigDecimal("1000.50")))
            }
        } finally {
            Locale.setDefault(defaultLocale)
        }
    }

    private fun assertInvalid(message: Int, form: DepositForm) {
        assertEquals(form.toString(), DepositInput.Invalid(message), form.toRequest(today))
    }
}
