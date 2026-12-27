package com.example.internetapi.models

import java.math.BigDecimal
import java.time.LocalDate

enum class BondType(val hasMargin: Boolean, val hasEarlyRedemptionFee: Boolean) {
    OTS(false, false),
    ROR(true, true),
    DOR(true, true),
    TOS(false, true),
    COI(true, true),
    EDO(true, true),
    ROS(true, true),
    ROD(true, true)
}

data class BondPeriod(
    val number: Int,
    val startDate: String,
    val endDate: String,
    /** Null until the rate of this period is entered. */
    val annualRate: BigDecimal?,
    /** Day the interest of this period is paid to the account. Null for bonds which pay it at redemption. */
    val paymentDate: String? = null,
    /** What was booked for this period. Null until it is paid. */
    val settlement: BondSettlement? = null,
    /** "MANUAL", "NBP" or "GUS". Null when there is no rate. */
    val rateSource: String? = null
)

/** Amounts are totals for all bonds. */
data class BondSettlement(
    val date: String,
    val grossInterest: BigDecimal,
    val tax: BigDecimal,
    val netInterest: BigDecimal
)

/** Amounts are totals for all bonds of the purchase. Profits may be negative. */
data class BondRedemption(
    /** False when an early redemption is not allowed today. The amounts are still given. */
    val available: Boolean,
    val deduction: BigDecimal,
    val grossProfit: BigDecimal,
    val tax: BigDecimal,
    val netProfit: BigDecimal,
    val payout: BigDecimal
)

data class BondValuation(
    val date: String,
    val accruedInterest: BigDecimal,
    val currentValue: BigDecimal,
    /** True when a missing period rate was replaced by the last known one. */
    val estimated: Boolean,
    /** Null when the bond has already matured. */
    val ifRedeemedToday: BondRedemption?
)

data class BondDetails(
    val id: Long,
    val accountId: Int,
    val type: String,
    val series: String,
    val quantity: Int,
    val nominalValue: BigDecimal,
    /** Per single bond. */
    val purchasePrice: BigDecimal,
    val purchaseDate: String,
    val maturityDate: String,
    val recordedDate: String,
    val margin: BigDecimal?,
    /** Per single bond. */
    val earlyRedemptionFee: BigDecimal?,
    val periods: List<BondPeriod>,
    val valuation: BondValuation,
    /** [quantity] counts only the bonds which are not redeemed. */
    val purchasedQuantity: Int = quantity,
    /** Periods whose payout waits for the rate. */
    val missingRates: List<Int> = emptyList(),
    /** Day the redemption money is paid. It may differ from [maturityDate]. */
    val maturityPaymentDate: String? = null,
    /** True when the purchase was paid from the account. */
    val deductedFromAccount: Boolean = false
) {
    /** Only a bond added by mistake may be deleted: nothing redeemed and nothing paid yet. */
    val deletable: Boolean
        get() = quantity == purchasedQuantity && periods.none { it.settlement != null }

    /** Null when the bond has already matured. */
    fun currentPeriod(today: LocalDate): BondPeriod? =
        periods.firstOrNull { today >= LocalDate.parse(it.startDate) && today < LocalDate.parse(it.endDate) }

    /** Periods whose rate may be entered or corrected. */
    fun editablePeriods(today: LocalDate): List<BondPeriod> = editablePeriods(type, periods, today)
}

/** One redemption. A bond redeemed in parts appears once for each part. */
data class ClosedBond(
    val redemptionId: Long,
    val id: Long,
    val accountId: Int,
    val type: String,
    val series: String,
    val quantity: Int,
    val nominalValue: BigDecimal,
    val purchasedQuantity: Int,
    /** Per single bond. */
    val purchasePrice: BigDecimal,
    val purchaseDate: String,
    val maturityDate: String,
    val recordedDate: String,
    val margin: BigDecimal?,
    /** Per single bond. */
    val earlyRedemptionFee: BigDecimal?,
    val periods: List<BondPeriod>,
    val redemptionDate: String,
    /** Per single bond. Null for redemption at maturity. */
    val price: BigDecimal?,
    val payout: BigDecimal,
    /** May be negative. */
    val netProfit: BigDecimal,
    /** Null for early redemption, as [tax]. */
    val grossInterest: BigDecimal?,
    val tax: BigDecimal?,
    val maturityPaymentDate: String? = null
) {
    /** Periods whose rate may be entered or corrected. */
    fun editablePeriods(today: LocalDate): List<BondPeriod> = editablePeriods(type, periods, today)
}

private fun editablePeriods(type: String, periods: List<BondPeriod>, today: LocalDate): List<BondPeriod> {
    if (BondType.values().none { it.name == type && it.hasMargin }) return emptyList()
    // The API rejects rates of later periods, because they are not announced yet.
    val firstTooLate = today.withDayOfMonth(1).plusMonths(2)
    return periods.filter { LocalDate.parse(it.startDate) < firstTooLate }
}

/** [price] is the net amount per bond which reached the account. A null date means today. */
data class RedeemBondRequest(val quantity: Int, val price: BigDecimal, val redemptionDate: String? = null)

/** Null fields are left out of the JSON, so the API applies its defaults. */
data class CreateBondRequest(
    val accountId: Int,
    val type: BondType,
    val quantity: Int,
    val purchasePrice: BigDecimal? = null,
    val firstPeriodRate: BigDecimal,
    val margin: BigDecimal? = null,
    val earlyRedemptionFee: BigDecimal? = null,
    val purchaseDate: String? = null,
    val deductFromAccount: Boolean? = null
)

/** The rate is the full annual percent, including the margin. */
data class BondRate(val number: Int, val annualRate: BigDecimal)

data class UpdateBondRatesRequest(val rates: List<BondRate>)
