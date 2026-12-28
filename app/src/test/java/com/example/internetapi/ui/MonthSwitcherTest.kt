package com.example.internetapi.ui

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class MonthSwitcherTest {

    private val defaultLocale = Locale.getDefault()

    @After
    fun restoreLocale() = Locale.setDefault(defaultLocale)

    @Test
    fun monthName_isPolishNominativeAndCapitalisedWhateverTheLocale() {
        val expected = listOf(
            "Styczeń", "Luty", "Marzec", "Kwiecień", "Maj", "Czerwiec",
            "Lipiec", "Sierpień", "Wrzesień", "Październik", "Listopad", "Grudzień"
        ).map { "$it 2026" }

        listOf(Locale.US, Locale("pl", "PL"), Locale.GERMANY).forEach { locale ->
            Locale.setDefault(locale)
            val names = (1..12).map { monthSwitcherLabels(LocalDate.of(2026, it, 15), 0).current }

            assertEquals("$locale", expected, names)
        }
    }

    @Test
    fun monthOffset_isAppliedAcrossYears() {
        assertEquals("Listopad 2025", monthSwitcherLabels(LocalDate.of(2026, 2, 20), -3).current)
        assertEquals("Styczeń 2027", monthSwitcherLabels(LocalDate.of(2026, 12, 31), 1).current)
    }

    @Test
    fun monthOffset_countsFromTheFirstDayOfTheMonth() {
        assertEquals("Luty 2026", monthSwitcherLabels(LocalDate.of(2026, 3, 31), -1).current)
    }

    @Test
    fun isCurrentMonth_isTrueOnlyWithoutOffset() {
        val base = LocalDate.of(2026, 12, 28)

        assertTrue(monthSwitcherLabels(base, 0).isCurrentMonth)
        assertFalse(monthSwitcherLabels(base, -1).isCurrentMonth)
        assertFalse(monthSwitcherLabels(base, -12).isCurrentMonth)
    }
}
