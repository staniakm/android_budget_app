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
    val annualRate: BigDecimal?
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
    val periods: List<BondPeriod>
) {
    /** Null when the bond has already matured. */
    fun currentPeriod(today: LocalDate): BondPeriod? =
        periods.firstOrNull { today >= LocalDate.parse(it.startDate) && today < LocalDate.parse(it.endDate) }
}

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
