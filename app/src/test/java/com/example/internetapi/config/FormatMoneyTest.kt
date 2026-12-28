package com.example.internetapi.config

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.util.Locale

/** \u00A0 is the no-break space, so an amount is never split between lines. */
class FormatMoneyTest {

    private val defaultLocale = Locale.getDefault()

    @After
    fun restoreLocale() {
        Locale.setDefault(defaultLocale)
    }

    @Test
    fun usesCommaGroupsThousandsAndAddsCurrency() {
        assertMoney("28\u00A0516,15\u00A0zł", "28516.15")
        assertMoney("1\u00A0000,00\u00A0zł", "1000")
        assertMoney("1\u00A0234\u00A0567,80\u00A0zł", "1234567.8")
        assertMoney("999,00\u00A0zł", "999")
    }

    @Test
    fun alwaysShowsTwoDecimals() {
        assertMoney("5,00\u00A0zł", "5")
        assertMoney("12,50\u00A0zł", "12.5")
        assertMoney("0,07\u00A0zł", "0.07")
    }

    @Test
    fun roundsHalfUp() {
        assertMoney("2,35\u00A0zł", "2.345")
        assertMoney("2,34\u00A0zł", "2.3449")
        assertMoney("-2,35\u00A0zł", "-2.345")
        assertMoney("1\u00A0000,00\u00A0zł", "999.995")
    }

    @Test
    fun negativeAmounts_startWithMinus() {
        assertMoney("-5,20\u00A0zł", "-5.20")
        assertMoney("-1\u00A0234,50\u00A0zł", "-1234.5")
        assertMoney("-100\u00A0000,00\u00A0zł", "-100000")
    }

    @Test
    fun zero_hasNoSign() {
        assertMoney("0,00\u00A0zł", "0")
        assertMoney("0,00\u00A0zł", "0.00")
        assertMoney("0,00\u00A0zł", "-0.001")
    }

    @Test
    fun doesNotDependOnTheDeviceLocale() {
        listOf("en-US", "de-DE", "fr-FR", "de-CH", "ar-EG").forEach {
            Locale.setDefault(Locale.forLanguageTag(it))

            assertEquals(it, "-28\u00A0516,15\u00A0zł", formatMoney(BigDecimal("-28516.15")))
        }
    }

    private fun assertMoney(expected: String, value: String) {
        assertEquals(value, expected, formatMoney(BigDecimal(value)))
    }
}
