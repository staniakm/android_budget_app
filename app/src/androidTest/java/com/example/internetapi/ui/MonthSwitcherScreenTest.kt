package com.example.internetapi.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class MonthSwitcherScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val defaultLocale = Locale.getDefault()
    private var offset by mutableStateOf(0)
    private val calls = mutableListOf<String>()

    @After
    fun restoreLocale() = Locale.setDefault(defaultLocale)

    @Test
    fun arrowsSurroundThePolishMonthName() {
        Locale.setDefault(Locale.US)
        offset = -1
        show()

        val previous = composeRule.onNodeWithContentDescription("Poprzedni").assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        val name = composeRule.onNodeWithText(name(-1)).assertIsDisplayed().getUnclippedBoundsInRoot()
        val next = composeRule.onNodeWithContentDescription("Następny").assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        assertTrue(previous.right <= name.left)
        assertTrue(name.right <= next.left)
    }

    @Test
    fun nextArrow_isDisabledOnTheCurrentMonth() {
        show()

        composeRule.onNodeWithContentDescription("Następny").assertIsNotEnabled().performClick()
        composeRule.onNodeWithContentDescription("Poprzedni").assertIsEnabled()
        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun arrowsAndName_callTheirCallbacks() {
        offset = -2
        show()

        composeRule.onNodeWithContentDescription("Poprzedni").performClick()
        composeRule.onNodeWithText(name(-3)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Następny").assertIsEnabled().performClick()
        composeRule.onNodeWithText(name(-2)).performClick()
        composeRule.onNodeWithText(name(0)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Następny").assertIsNotEnabled()
        assertEquals(listOf("previous", "next", "current"), calls)
    }

    private fun show() {
        composeRule.setContent {
            MaterialTheme {
                UnifiedMonthSwitcher(
                    labels = monthSwitcherLabels(monthOffset = offset),
                    onPrevious = { calls += "previous"; offset -= 1 },
                    onCurrent = { calls += "current"; offset = 0 },
                    onNext = { calls += "next"; offset += 1 }
                )
            }
        }
    }

    private fun name(monthOffset: Int): String {
        val date = LocalDate.now().withDayOfMonth(1).plusMonths(monthOffset.toLong())
        return "${MONTHS[date.monthValue - 1]} ${date.year}"
    }

    private companion object {
        val MONTHS = listOf(
            "Styczeń", "Luty", "Marzec", "Kwiecień", "Maj", "Czerwiec",
            "Lipiec", "Sierpień", "Wrzesień", "Październik", "Listopad", "Grudzień"
        )
    }
}
