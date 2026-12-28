package com.example.internetapi.ui

import android.content.Context
import android.content.Intent
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inspector.WindowInspector
import android.widget.DatePicker
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.internetapi.R
import com.example.internetapi.models.Account
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The account edit screen. It is launched as the real activity, so nothing is saved here:
 * that would reach the configured server.
 */
@RunWith(AndroidJUnit4::class)
class AccountUpdateFieldsTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun amount_isPrefilledWithADecimalCommaAndACurrencySuffix() {
        launch().use {
            val field = amountField().fetchSemanticsNode()
            assertEquals("1164,75", field.config[SemanticsProperties.EditableText].text)
            val suffix = composeRule.onNodeWithText("zł", useUnmergedTree = true)
                .assertIsDisplayed().fetchSemanticsNode()
            assertTrueContains(field.boundsInRoot, suffix.boundsInRoot.center)
        }
    }

    @Test
    fun amount_usesTheNumericKeyboard() {
        launch().use { scenario ->
            amountField().performClick()
            composeRule.waitForIdle()

            val info = EditorInfo()
            scenario.onActivity { activity ->
                val composeView = activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ViewGroup
                composeView.getChildAt(0).onCreateInputConnection(info)
            }

            assertEquals(InputType.TYPE_CLASS_NUMBER, info.inputType and InputType.TYPE_MASK_CLASS)
        }
    }

    private fun amountField() =
        composeRule.onNode(hasSetTextAction() and hasText(context.getString(R.string.account_money)))

    private fun assertTrueContains(bounds: androidx.compose.ui.geometry.Rect, point: Offset) =
        org.junit.Assert.assertTrue("$point not in $bounds", bounds.contains(point))

    private fun launch(): ActivityScenario<AccountUpdateActivity> =
        ActivityScenario.launch(
            Intent(context, AccountUpdateActivity::class.java).putExtra(
                "account",
                Account(2, "Main", BigDecimal("1164.75"), BigDecimal.ZERO, BigDecimal.ZERO)
            )
        )
}

/**
 * The date of a new receipt. The dialog is never confirmed: a shop name would be sent to the
 * configured server.
 */
@RunWith(AndroidJUnit4::class)
class ReceiptDateFieldTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val today = LocalDate.now()
    private val other = today.minusDays(40)

    @Test
    fun dateField_showsTodayInPolishWithoutACalendar() {
        launch().use {
            composeRule.dateField().assertIsDisplayed().assert(hasText(polishDate(today)))
            composeRule.assertNoDatePicker()
        }
    }

    @Test
    fun confirmedDate_isShownAndCancelledDateIsNot() {
        launch().use {
            composeRule.pickDate(other, context.getString(R.string.ok))
            composeRule.dateField().assert(hasText(polishDate(other)))

            composeRule.pickDate(today.minusDays(3), context.getString(R.string.cancel))
            composeRule.dateField().assert(hasText(polishDate(other)))
        }
    }

    private fun launch(): ActivityScenario<AccountOutcomeRegisterActivity> {
        val scenario = ActivityScenario.launch<AccountOutcomeRegisterActivity>(
            Intent(context, AccountOutcomeRegisterActivity::class.java)
                .putExtra("accountId", 2)
                .putExtra("accountName", "Main")
        )
        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodes(dateFieldMatcher()).fetchSemanticsNodes().isNotEmpty()
        }
        return scenario
    }
}

internal fun polishDate(date: LocalDate): String =
    date.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("pl", "PL")))

internal fun dateFieldMatcher() = hasText("Data") and hasAnyAncestor(isDialog())

internal fun androidx.compose.ui.test.junit4.ComposeTestRule.dateField() = onNode(dateFieldMatcher())

/**
 * The date picker of any window. Espresso is not used: it needs the window to have focus, which a
 * loaded emulator does not always give to a new dialog in time.
 */
private fun findDatePicker(): DatePicker? {
    fun find(view: View): DatePicker? = when (view) {
        is DatePicker -> view
        is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { find(view.getChildAt(it)) }
        else -> null
    }
    var picker: DatePicker? = null
    InstrumentationRegistry.getInstrumentation().runOnMainSync {
        picker = WindowInspector.getGlobalWindowViews().filter { it.isAttachedToWindow }
            .firstNotNullOfOrNull { find(it) }
    }
    return picker
}

internal fun androidx.compose.ui.test.junit4.ComposeTestRule.assertNoDatePicker() {
    waitForIdle()
    assertNull(findDatePicker())
}

/**
 * Taps the date field near its end, sets [date] in the dialog which opens and presses its
 * [button]. The date dialog is the newest one, so its button is the last one with that text.
 */
internal fun androidx.compose.ui.test.junit4.ComposeTestRule.pickDate(date: LocalDate, button: String) {
    dateField().performTouchInput { click(Offset(width * 0.9f, centerY)) }
    var picker: DatePicker? = null
    waitUntil(10_000L) { findDatePicker().also { picker = it } != null }
    runOnUiThread { picker!!.updateDate(date.year, date.monthValue - 1, date.dayOfMonth) }
    waitForIdle()
    onAllNodes(hasText(button) and hasAnyAncestor(isDialog())).onLast().performClick()
    waitUntil(10_000L) { findDatePicker() == null }
}
