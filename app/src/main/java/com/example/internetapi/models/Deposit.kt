package com.example.internetapi.models

import java.math.BigDecimal

data class DepositProfit(
    val grossInterest: BigDecimal,
    val tax: BigDecimal,
    val netInterest: BigDecimal,
    val payout: BigDecimal
)

data class DepositDetails(
    val id: Long,
    val name: String,
    val accountId: Int,
    val amount: BigDecimal,
    val annualRate: BigDecimal,
    val startDate: String,
    val endDate: String,
    val autoRenew: Boolean,
    val earlyCloseInterestPercent: BigDecimal,
    val atMaturity: DepositProfit,
    val accruedInterest: BigDecimal,
    val ifClosedToday: DepositProfit,
    val lostNetInterest: BigDecimal
)

data class ClosedDeposit(
    val id: Long,
    val name: String,
    val accountId: Int,
    val amount: BigDecimal,
    val annualRate: BigDecimal,
    val startDate: String,
    val endDate: String,
    val closedDate: String,
    val grossInterest: BigDecimal,
    val tax: BigDecimal,
    val netInterest: BigDecimal,
    val payout: BigDecimal,
    /** Id of the direct successor, or null when the money was paid out to the account. */
    val renewedDepositId: Long?
)

/** Null fields are left out of the JSON, so the API applies its defaults. */
data class CreateDepositRequest(
    val name: String,
    val accountId: Int,
    val amount: BigDecimal,
    val annualRate: BigDecimal,
    val endDate: String,
    val startDate: String? = null,
    val autoRenew: Boolean? = null,
    val earlyCloseInterestPercent: BigDecimal? = null,
    val deductFromAccount: Boolean? = null
)

data class UpdateDepositRequest(val autoRenew: Boolean)

data class CloseDepositRequest(val grossInterest: BigDecimal? = null, val tax: BigDecimal? = null)
