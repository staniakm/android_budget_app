package com.example.internetapi.ui

import com.example.internetapi.models.MonthBudget
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class ChartSlicesTest {

    @Test
    fun largeCategories_areSortedByAmountDescending() {
        val slices = chartSlices(listOf(budget("Fuel", "100"), budget("Food", "300"), budget("Home", "200")))

        assertEquals(listOf("Food", "Home", "Fuel"), slices.map { it.category })
        assertAmounts(slices, "300", "200", "100")
    }

    @Test
    fun smallCategories_areSummedIntoTheLastSliceEvenWhenItIsTheLargest() {
        val slices = chartSlices(
            listOf(
                budget("Sweets", "40"),
                budget("Food", "50"),
                budget("Press", "39.50"),
                budget("Toys", "0.01")
            )
        )

        assertEquals(listOf("Food", "Reszta"), slices.map { it.category })
        assertAmounts(slices, "50", "79.51")
    }

    @Test
    fun fortyIsSmallAndAnythingAboveItIsNot() {
        val slices = chartSlices(listOf(budget("Edge", "40.00"), budget("Above", "40.01")))

        assertEquals(listOf("Above", "Reszta"), slices.map { it.category })
    }

    @Test
    fun withoutSmallCategories_thereIsNoRestSlice() {
        assertEquals(listOf("Food"), chartSlices(listOf(budget("Food", "41"))).map { it.category })
    }

    @Test
    fun onlySmallCategories_makeOneSlice() {
        val slices = chartSlices(listOf(budget("Press", "10"), budget("Toys", "20")))

        assertEquals(listOf("Reszta"), slices.map { it.category })
        assertAmounts(slices, "30")
        assertEquals(listOf(100), slices.map { it.percent })
    }

    @Test
    fun nothingSpentOrLess_isIgnored() {
        val slices = chartSlices(listOf(budget("Food", "100"), budget("Zero", "0.00"), budget("Return", "-30")))

        assertEquals(listOf("Food"), slices.map { it.category })
        assertEquals(listOf(100), slices.map { it.percent })
        assertEquals(emptyList<ChartSlice>(), chartSlices(listOf(budget("Zero", "0"), budget("Return", "-30"))))
        assertEquals(emptyList<ChartSlice>(), chartSlices(emptyList()))
    }

    @Test
    fun percent_isTheShareOfAllShownSlicesRoundedHalfUp() {
        // 62.5 and 37.5 of 200, where the small ones are part of the total.
        val slices = chartSlices(listOf(budget("Food", "125"), budget("Press", "40"), budget("Toys", "35")))

        assertEquals(listOf(63, 38), slices.map { it.percent })
    }

    @Test
    fun percent_ofThirdsIsRoundedToTheNearest() {
        val slices = chartSlices(listOf(budget("Food", "200"), budget("Home", "100")))

        assertEquals(listOf(67, 33), slices.map { it.percent })
    }

    /** Compares values, not scales. */
    private fun assertAmounts(slices: List<ChartSlice>, vararg expected: String) {
        assertEquals(
            expected.map { BigDecimal(it).stripTrailingZeros() },
            slices.map { it.spent.stripTrailingZeros() }
        )
    }

    private fun budget(category: String, spent: String) =
        MonthBudget(1, category, BigDecimal(spent), BigDecimal.ZERO, 0)
}
