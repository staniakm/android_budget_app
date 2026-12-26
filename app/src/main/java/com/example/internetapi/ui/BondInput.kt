package com.example.internetapi.ui

import com.example.internetapi.R
import com.example.internetapi.models.BondDetails
import com.example.internetapi.models.BondRate
import com.example.internetapi.models.BondType
import com.example.internetapi.models.CreateBondRequest
import com.example.internetapi.models.UpdateBondRatesRequest
import java.math.BigDecimal
import java.time.LocalDate

private val MAX_QUANTITY = BigDecimal("1000000")
private val MAX_PRICE = BigDecimal("100")
private val MAX_PERCENT = BigDecimal("100")
private val MAX_FEE = BigDecimal("100")

/** A null [purchaseDate] means today, as decided by the server. */
data class BondForm(
    val accountId: Int?,
    val type: BondType?,
    val quantity: String,
    val purchasePrice: String,
    val firstPeriodRate: String,
    val margin: String,
    val earlyRedemptionFee: String,
    val purchaseDate: LocalDate?,
    val deductFromAccount: Boolean
) {
    fun toRequest(today: LocalDate): DepositInput<CreateBondRequest> {
        if (accountId == null) return DepositInput.Invalid(R.string.error_deposit_account)
        if (type == null) return DepositInput.Invalid(R.string.error_bond_type)
        val parsedQuantity = parseQuantity(quantity) ?: return DepositInput.Invalid(R.string.error_bond_quantity)
        val parsedPrice = parsePrice(purchasePrice)
            ?: return DepositInput.Invalid(R.string.error_bond_purchase_price)
        val parsedRate = parseDecimal(firstPeriodRate, 4)?.takeIf { it <= MAX_PERCENT }
            ?: return DepositInput.Invalid(R.string.error_deposit_rate)
        val parsedMargin = if (type.hasMargin) {
            parseDecimal(margin, 4)?.takeIf { it <= MAX_PERCENT }
                ?: return DepositInput.Invalid(R.string.error_bond_margin)
        } else {
            null
        }
        val parsedFee = if (type.hasEarlyRedemptionFee) {
            parseDecimal(earlyRedemptionFee, 2)?.takeIf { it <= MAX_FEE }
                ?: return DepositInput.Invalid(R.string.error_bond_fee)
        } else {
            null
        }
        if (purchaseDate != null && purchaseDate > today) {
            return DepositInput.Invalid(R.string.error_bond_purchase_date)
        }

        return DepositInput.Valid(
            CreateBondRequest(
                accountId = accountId,
                type = type,
                quantity = parsedQuantity.toInt(),
                purchasePrice = parsedPrice,
                firstPeriodRate = parsedRate,
                margin = parsedMargin,
                earlyRedemptionFee = parsedFee,
                purchaseDate = purchaseDate?.toString(),
                deductFromAccount = deductFromAccount
            )
        )
    }
}

/** Total price of the purchase, or null when either text is not valid. */
fun bondPurchaseAmount(quantity: String, purchasePrice: String): BigDecimal? {
    val parsedQuantity = parseQuantity(quantity) ?: return null
    return parsePrice(purchasePrice)?.multiply(parsedQuantity)
}

/** Collects the changed rates. Keys of [texts] are period numbers. */
fun bondRatesInput(
    bond: BondDetails,
    today: LocalDate,
    texts: Map<Int, String>
): DepositInput<UpdateBondRatesRequest> {
    val rates = mutableListOf<BondRate>()
    for (period in bond.editablePeriods(today)) {
        val text = texts[period.number] ?: continue
        val saved = period.annualRate
        if (text.isBlank()) {
            if (saved == null) continue
            return DepositInput.Invalid(R.string.error_bond_rate_removed)
        }
        if (saved != null && parseDecimal(text, Int.MAX_VALUE)?.compareTo(saved) == 0) continue
        val rate = parseDecimal(text, 4)?.takeIf { it <= MAX_PERCENT }
            ?: return DepositInput.Invalid(R.string.error_deposit_rate)
        if (period.number > 1 && bond.margin != null && rate < bond.margin) {
            return DepositInput.Invalid(R.string.error_bond_rate_below_margin)
        }
        rates += BondRate(period.number, rate)
    }
    return if (rates.isEmpty()) {
        DepositInput.Invalid(R.string.error_bond_rates_unchanged)
    } else {
        DepositInput.Valid(UpdateBondRatesRequest(rates))
    }
}

private fun parseQuantity(text: String): BigDecimal? =
    parseDecimal(text, 0)?.takeIf { it > BigDecimal.ZERO && it <= MAX_QUANTITY }

private fun parsePrice(text: String): BigDecimal? =
    parseDecimal(text, 2)?.takeIf { it > BigDecimal.ZERO && it <= MAX_PRICE }
