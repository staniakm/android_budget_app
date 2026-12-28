package com.example.internetapi.ui

import java.text.DecimalFormatSymbols
import java.util.Locale
import androidx.annotation.StringRes
import com.example.internetapi.R
import com.example.internetapi.models.CloseDepositRequest
import com.example.internetapi.models.CreateDepositRequest
import java.math.BigDecimal
import java.text.DecimalFormat
import java.time.LocalDate

private const val MAX_NAME_LENGTH = 100
private val MAX_AMOUNT = BigDecimal("9999999999999.99")
private val MAX_PERCENT = BigDecimal("100")
private val PLAIN_NUMBER = Regex("\\d+(\\.\\d+)?")

sealed class DepositInput<out T> {
    data class Valid<T>(val value: T) : DepositInput<T>()
    data class Invalid(@StringRes val message: Int) : DepositInput<Nothing>()
}

/** A null [startDate] means today, as decided by the server. */
data class DepositForm(
    val name: String,
    val accountId: Int?,
    val amount: String,
    val annualRate: String,
    val endDate: LocalDate?,
    val startDate: LocalDate?,
    val autoRenew: Boolean,
    val earlyCloseInterestPercent: String,
    val deductFromAccount: Boolean
) {
    fun toRequest(today: LocalDate): DepositInput<CreateDepositRequest> {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty() || trimmedName.length > MAX_NAME_LENGTH) {
            return DepositInput.Invalid(R.string.error_deposit_name)
        }
        if (accountId == null) return DepositInput.Invalid(R.string.error_deposit_account)
        val parsedAmount = parseDecimal(amount, 2)?.takeIf { it > BigDecimal.ZERO && it <= MAX_AMOUNT }
            ?: return DepositInput.Invalid(R.string.error_deposit_amount)
        val parsedRate = parseDecimal(annualRate, 4)?.takeIf { it <= MAX_PERCENT }
            ?: return DepositInput.Invalid(R.string.error_deposit_rate)
        val parsedPercent = if (earlyCloseInterestPercent.isBlank()) {
            BigDecimal.ZERO
        } else {
            parseDecimal(earlyCloseInterestPercent, 2)?.takeIf { it <= MAX_PERCENT }
                ?: return DepositInput.Invalid(R.string.error_deposit_early_percent)
        }
        if (startDate != null && startDate > today) return DepositInput.Invalid(R.string.error_deposit_start_date)
        if (endDate == null || endDate <= today) return DepositInput.Invalid(R.string.error_deposit_end_date)

        return DepositInput.Valid(
            CreateDepositRequest(
                name = trimmedName,
                accountId = accountId,
                amount = parsedAmount,
                annualRate = parsedRate,
                endDate = endDate.toString(),
                startDate = startDate?.toString(),
                autoRenew = autoRenew,
                earlyCloseInterestPercent = parsedPercent,
                deductFromAccount = deductFromAccount
            )
        )
    }
}

fun closeDepositInput(grossInterest: String, tax: String): DepositInput<CloseDepositRequest> {
    if (grossInterest.isBlank()) {
        return if (tax.isBlank()) {
            DepositInput.Valid(CloseDepositRequest())
        } else {
            DepositInput.Invalid(R.string.error_deposit_tax_without_interest)
        }
    }
    val parsedInterest = parseDecimal(grossInterest, 2)?.takeIf { it <= MAX_AMOUNT }
        ?: return DepositInput.Invalid(R.string.error_deposit_gross_interest)
    if (tax.isBlank()) return DepositInput.Valid(CloseDepositRequest(parsedInterest))
    val parsedTax = parseDecimal(tax, 2)?.takeIf { it <= parsedInterest }
        ?: return DepositInput.Invalid(R.string.error_deposit_tax)
    return DepositInput.Valid(CloseDepositRequest(parsedInterest, parsedTax))
}

/** Rejects too many decimals instead of rounding, so "10.000" is never read as 10. */
fun parseDecimal(text: String, maxDecimals: Int): BigDecimal? =
    text.filterNot { it.isWhitespace() }
        .replace(',', '.')
        .takeIf { PLAIN_NUMBER.matches(it) }
        ?.toBigDecimalOrNull()
        ?.takeIf { it.scale() <= maxDecimals }

fun formatPercent(value: BigDecimal): String =
    DecimalFormat("0.####", DecimalFormatSymbols(Locale("pl", "PL"))).format(value)
