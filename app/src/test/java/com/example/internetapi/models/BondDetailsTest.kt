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
        periods = listOf(first, second)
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
}
