package com.example.internetapi.ui

import com.example.internetapi.R
import com.example.internetapi.models.BondDetails
import com.example.internetapi.models.BondPeriod
import com.example.internetapi.models.BondRate
import com.example.internetapi.models.BondType
import com.example.internetapi.models.ClosedBond
import com.example.internetapi.models.CreateBondRequest
import com.example.internetapi.models.RedeemBondRequest
import com.example.internetapi.models.UpdateBondRatesRequest
import java.math.BigDecimal
import java.time.LocalDate

private val MAX_QUANTITY = BigDecimal("1000000")
private val MAX_PRICE = BigDecimal("100")
private val MAX_PERCENT = BigDecimal("100")
private val MAX_FEE = BigDecimal("100")
private val MAX_REDEMPTION_PRICE = BigDecimal("100000")
private const val SEPARATE_INTEREST_DAYS = 7L
private val CAPITALIZED_TYPES = listOf(BondType.TOS, BondType.EDO, BondType.ROS, BondType.ROD).map { it.name }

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

/** A null [redemptionDate] means today, as decided by the server. The server also checks the price range. */
data class BondRedeemForm(val quantity: String, val price: String, val redemptionDate: LocalDate?) {
    fun toRequest(bond: BondDetails, today: LocalDate): DepositInput<RedeemBondRequest> {
        val parsedQuantity = parseQuantity(quantity)?.takeIf { it <= bond.quantity.toBigDecimal() }
            ?: return DepositInput.Invalid(R.string.error_bond_redeem_quantity)
        val parsedPrice = parseRedemptionPrice(price)
            ?: return DepositInput.Invalid(R.string.error_bond_redeem_price)
        val date = redemptionDate ?: today
        if (date > today) return DepositInput.Invalid(R.string.error_bond_redeem_date_future)
        if (date < LocalDate.parse(bond.recordedDate)) {
            return DepositInput.Invalid(R.string.error_bond_redeem_date_recorded)
        }
        if (date >= LocalDate.parse(bond.maturityDate)) {
            return DepositInput.Invalid(R.string.error_bond_redeem_matured)
        }

        return DepositInput.Valid(
            RedeemBondRequest(parsedQuantity.toInt(), parsedPrice, redemptionDate?.toString())
        )
    }
}

/** Total amount of the redemption, or null when either text is not valid. */
fun bondRedemptionAmount(quantity: String, price: String): BigDecimal? {
    val parsedQuantity = parseQuantity(quantity) ?: return null
    return parseRedemptionPrice(price)?.multiply(parsedQuantity)
}

/**
 * The period whose interest was paid shortly before [redemptionDate], so the user might
 * count it in the redemption price. Payments before the bond was recorded are never booked.
 */
fun interestPaidSeparately(bond: BondDetails, redemptionDate: LocalDate): BondPeriod? {
    val recordedDate = LocalDate.parse(bond.recordedDate)
    return bond.periods.firstOrNull { period ->
        val paymentDate = period.paymentDate?.let { LocalDate.parse(it) } ?: return@firstOrNull false
        paymentDate >= recordedDate &&
            redemptionDate > paymentDate &&
            redemptionDate <= paymentDate.plusDays(SEPARATE_INTEREST_DAYS)
    }
}

/** Collects the changed rates. Keys of [texts] are period numbers. */
fun bondRatesInput(
    bond: BondDetails,
    today: LocalDate,
    texts: Map<Int, String>
): DepositInput<UpdateBondRatesRequest> = changedRates(bond.editablePeriods(today), bond.margin, texts)

/** Collects the changed rates. Keys of [texts] are period numbers. */
fun bondRatesInput(
    bond: ClosedBond,
    today: LocalDate,
    texts: Map<Int, String>
): DepositInput<UpdateBondRatesRequest> = changedRates(bond.editablePeriods(today), bond.margin, texts)

/**
 * Whether saving [rates], which are only the changed ones, changes money already booked.
 * [maturityBooked] means that the redemption at maturity has been paid.
 */
fun changesBookedAmount(
    type: String,
    periods: List<BondPeriod>,
    rates: List<BondRate>,
    maturityBooked: Boolean
): Boolean {
    val changed = rates.map { it.number }.toSet()
    if (periods.any { it.settlement != null && it.number in changed }) return true
    if (!maturityBooked || changed.isEmpty()) return false
    return type in CAPITALIZED_TYPES || periods.maxOfOrNull { it.number } in changed
}

private fun changedRates(
    editablePeriods: List<BondPeriod>,
    margin: BigDecimal?,
    texts: Map<Int, String>
): DepositInput<UpdateBondRatesRequest> {
    val rates = mutableListOf<BondRate>()
    for (period in editablePeriods) {
        val text = texts[period.number] ?: continue
        val saved = period.annualRate
        if (text.isBlank()) {
            if (saved == null) continue
            return DepositInput.Invalid(R.string.error_bond_rate_removed)
        }
        if (saved != null && parseDecimal(text, Int.MAX_VALUE)?.compareTo(saved) == 0) continue
        val rate = parseDecimal(text, 4)?.takeIf { it <= MAX_PERCENT }
            ?: return DepositInput.Invalid(R.string.error_deposit_rate)
        if (period.number > 1 && margin != null && rate < margin) {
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

private fun parseRedemptionPrice(text: String): BigDecimal? =
    parseDecimal(text, 2)?.takeIf { it > BigDecimal.ZERO && it <= MAX_REDEMPTION_PRICE }
