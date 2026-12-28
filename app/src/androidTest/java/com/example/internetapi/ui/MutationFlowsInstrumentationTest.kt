package com.example.internetapi.ui

import androidx.compose.ui.test.onNodeWithContentDescription
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.internetapi.R
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MutationFlowsInstrumentationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<AccountDetailsActivity>()

    private fun chooseAction(label: String) {
        composeRule.onNodeWithContentDescription("Dodaj").performClick()
        composeRule.onNodeWithText(label).performClick()
    }

    /** The title repeats the label of the button which opens the dialog. */
    private fun assertDialogShows(title: String) {
        composeRule.onNode(hasText(title) and hasAnyAncestor(isDialog())).assertIsDisplayed()
    }

    @Test
    fun addIncomeMutationFlow_opensAddIncomeDialog() {
        val addIncomeLabel = composeRule.activity.getString(R.string.add_income)
        val addIncomeDialogTitle = composeRule.activity.getString(R.string.dialog_title_add_account_income)

        chooseAction(addIncomeLabel)

        assertDialogShows(addIncomeDialogTitle)
    }

    @Test
    fun transferMoneyMutationFlow_opensTransferDialog() {
        val transferMoneyLabel = composeRule.activity.getString(R.string.transfer_money)
        val transferMoneyDialogTitle = composeRule.activity.getString(R.string.dialog_title_transfer_money)

        chooseAction(transferMoneyLabel)

        assertDialogShows(transferMoneyDialogTitle)
    }

    @Test
    fun addIncomeMutationFlow_showsExpectedMutationInputs() {
        val addIncomeLabel = composeRule.activity.getString(R.string.add_income)
        val addIncomeDialogTitle = composeRule.activity.getString(R.string.dialog_title_add_account_income)
        val valueLabel = composeRule.activity.getString(R.string.label_value)
        val descriptionLabel = composeRule.activity.getString(R.string.label_description)

        chooseAction(addIncomeLabel)
        assertDialogShows(addIncomeDialogTitle)
        composeRule.onNodeWithText(valueLabel).assertIsDisplayed()
        composeRule.onNodeWithText(descriptionLabel).assertIsDisplayed()
    }

    @Test
    fun transferMutationFlow_showsExpectedMutationInputs() {
        val transferMoneyLabel = composeRule.activity.getString(R.string.transfer_money)
        val transferMoneyDialogTitle = composeRule.activity.getString(R.string.dialog_title_transfer_money)
        val valueLabel = composeRule.activity.getString(R.string.label_value)
        val targetAccountLabel = composeRule.activity.getString(R.string.label_target_account)

        chooseAction(transferMoneyLabel)
        assertDialogShows(transferMoneyDialogTitle)
        composeRule.onNodeWithText(valueLabel).assertIsDisplayed()
        composeRule.onNodeWithText(targetAccountLabel).assertIsDisplayed()
    }

    @Test
    fun accountOutcomeDetailsMutationScreen_launchesWithRequiredExtras() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val intent = Intent(context, AccountOutcomeDetails::class.java).apply {
            putExtra("accountId", 1)
            putExtra("name", "Main")
            putExtra("outcome", "0.00")
        }

        ActivityScenario.launch<AccountOutcomeDetails>(intent).use { scenario ->
            scenario.onActivity { activity ->
                assertFalse(activity.isFinishing)
            }
        }
    }
}
