package com.example.internetapi.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import kotlin.math.sqrt

class ChartColorsTest {

    @Test
    fun eachSlice_hasAnOpaqueColour() {
        forAllRings { slices ->
            val colors = chartColors(slices)

            assertEquals(slices.size, colors.size)
            colors.forEach { assertEquals(1f, it.alpha, 0f) }
        }
    }

    @Test
    fun colours_dependOnThePositionAndNotOnTheName() {
        assertEquals(
            chartColors(slices("Food", "Fuel", "Home")),
            chartColors(slices("JEDZENIE DOM", "JEDZENIE MIASTO", "PALIWO"))
        )
    }

    @Test
    fun rest_staysGrey() {
        val grey = categoryStyle("Reszta").color

        assertEquals(listOf(grey), chartColors(slices("Reszta")))
        (1..30).forEach {
            assertEquals("$it categories", grey, chartColors(slices(it, rest = true)).last())
        }
    }

    @Test
    fun neighboursOnTheRing_areClearlyDifferent() {
        forAllRings { slices ->
            val colors = chartColors(slices)
            if (colors.size > 1) {
                // The ring is closed, so the last slice touches the first one.
                colors.indices.forEach {
                    val next = (it + 1) % colors.size
                    val distance = distance(colors[it], colors[next])
                    assertTrue("Slices $it and $next of ${colors.size} differ by $distance", distance >= NEIGHBOURS)
                }
            }
        }
    }

    @Test
    fun upToEightCategories_haveDifferentColours() {
        (1..8).forEach { count ->
            listOf(false, true).forEach { rest ->
                val colors = chartColors(slices(count, rest))
                colors.indices.forEach { first ->
                    (first + 1 until colors.size).forEach { second ->
                        val distance = distance(colors[first], colors[second])
                        assertTrue("Slices $first and $second of $count differ by $distance", distance >= ANY_TWO)
                    }
                }
            }
        }
    }

    private fun forAllRings(check: (List<ChartSlice>) -> Unit) {
        (1..40).forEach {
            check(slices(it, rest = false))
            check(slices(it, rest = true))
        }
    }

    private fun slices(count: Int, rest: Boolean) =
        slices(*(List(count) { "C$it" } + if (rest) listOf("Reszta") else emptyList()).toTypedArray())

    private fun slices(vararg names: String) = names.map { ChartSlice(it, BigDecimal(100), 0) }

    /** How different two colours look (CIE76 in the Lab space). */
    private fun distance(first: Color, second: Color): Float {
        val a = first.convert(ColorSpaces.CieLab)
        val b = second.convert(ColorSpaces.CieLab)
        val l = a.red - b.red
        val u = a.green - b.green
        val v = a.blue - b.blue
        return sqrt(l * l + u * u + v * v)
    }

    private companion object {
        const val NEIGHBOURS = 25f
        const val ANY_TWO = 10f
    }
}
