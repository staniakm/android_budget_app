package com.example.internetapi.models

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class BondDetailsTest {

    private val first = BondPeriod(1, "2026-03-31", "2026-04-30", BigDecimal("4.75"))
    private val second = BondPeriod(2, "2026-04-30", "2026-05-31", null)
    private val bond = BondDetails(
        id = 1,
        accountId = 1,
        type = "ROR",
        series = "ROR0526",
        quantity = 1,
        nominalValue = BigDecimal("100.00"),
        purchasePrice = BigDecimal("100.00"),
        purchaseDate = "2026-03-31",
        maturityDate = "2026-05-31",
        recordedDate = "2026-03-31",
        margin = BigDecimal("0.00"),
        earlyRedemptionFee = BigDecimal("0.50"),
        periods = listOf(first, second),
        valuation = BondValuation("2026-04-10", BigDecimal("0.13"), BigDecimal("100.13"), false, null)
    )

    @Test
    fun currentPeriod_includesStartAndExcludesEnd() {
        listOf(
            "2026-03-30" to null,
            "2026-03-31" to first,
            "2026-04-29" to first,
            "2026-04-30" to second,
            "2026-05-30" to second,
            "2026-05-31" to null
        ).forEach { (today, expected) ->
            assertEquals(today, expected, bond.currentPeriod(LocalDate.parse(today)))
        }
    }

    @Test
    fun editablePeriods_existOnlyForKnownTypesWithMargin() {
        val today = LocalDate.of(2026, 4, 10)

        listOf("ROR", "DOR", "COI", "EDO", "ROS", "ROD").forEach {
            assertEquals(it, listOf(first, second), bond.copy(type = it).editablePeriods(today))
        }
        listOf("OTS", "TOS", "XYZ").forEach {
            assertEquals(it, emptyList<BondPeriod>(), bond.copy(type = it).editablePeriods(today))
        }
    }

    @Test
    fun editablePeriods_startNoLaterThanEndOfNextMonth() {
        // Today, the last start date that is included and the first one that is not.
        listOf(
            Triple("2026-12-01", "2027-01-31", "2027-02-01"),
            Triple("2026-12-26", "2027-01-31", "2027-02-01"),
            Triple("2026-12-31", "2027-01-31", "2027-02-01"),
            Triple("2026-11-30", "2026-12-31", "2027-01-01"),
            Triple("2027-01-31", "2027-02-28", "2027-03-01"),
            Triple("2028-01-31", "2028-02-29", "2028-03-01"),
            Triple("2027-02-28", "2027-03-31", "2027-04-01")
        ).forEach { (today, included, excluded) ->
            val editable = BondPeriod(1, included, "2040-01-01", null)
            val tooEarly = BondPeriod(2, excluded, "2040-01-01", null)

            assertEquals(
                today,
                listOf(editable),
                bond.copy(periods = listOf(editable, tooEarly)).editablePeriods(LocalDate.parse(today))
            )
        }
    }

    @Test
    fun editablePeriodsOfClosedBond_followTheSameRule() {
        val included = BondPeriod(1, "2027-01-31", "2027-02-28", null)
        val excluded = BondPeriod(2, "2027-02-01", "2027-03-01", null)
        val closed = ClosedBond(
            redemptionId = 1,
            id = 1,
            accountId = 1,
            type = "ROR",
            series = "ROR0526",
            quantity = 1,
            nominalValue = BigDecimal("100.00"),
            purchasedQuantity = 1,
            purchasePrice = BigDecimal("100.00"),
            purchaseDate = "2026-03-31",
            maturityDate = "2026-05-31",
            recordedDate = "2026-03-31",
            margin = BigDecimal("0.00"),
            earlyRedemptionFee = BigDecimal("0.50"),
            periods = listOf(included, excluded),
            redemptionDate = "2026-05-31",
            price = null,
            payout = BigDecimal("100.00"),
            netProfit = BigDecimal("0.00"),
            grossInterest = BigDecimal("0.00"),
            tax = BigDecimal("0.00")
        )
        val today = LocalDate.of(2026, 12, 26)

        listOf("ROR", "DOR", "COI", "EDO", "ROS", "ROD").forEach {
            assertEquals(it, listOf(included), closed.copy(type = it).editablePeriods(today))
        }
        listOf("OTS", "TOS", "XYZ").forEach {
            assertEquals(it, emptyList<BondPeriod>(), closed.copy(type = it).editablePeriods(today))
        }
    }

    @Test
    fun editablePeriods_includeAllPeriodsAfterMaturity() {
        assertEquals(listOf(first, second), bond.editablePeriods(LocalDate.of(2026, 12, 26)))
    }
}
