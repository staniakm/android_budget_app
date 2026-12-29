package com.example.internetapi.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals

internal const val RETRY = "Spróbuj ponownie"

/** The lasting error state of a list which failed to load. A snackbar would be a second message. */
internal fun ComposeContentTestRule.awaitLoadError(message: String) {
    waitUntil(5_000L) { onAllNodesWithText(RETRY).fetchSemanticsNodes().isNotEmpty() }
    waitForIdle()
    assertEquals(1, onAllNodesWithText(message).fetchSemanticsNodes().size)
    onNodeWithText(message).assertIsDisplayed()
    onNode(hasText(RETRY) and hasClickAction()).assertIsDisplayed()
}

internal fun ComposeContentTestRule.assertNoLoadError(message: String) {
    onNodeWithText(RETRY).assertDoesNotExist()
    onNodeWithText(message).assertDoesNotExist()
}

/** Taps the retry button and waits until [loads] counts another request. */
internal fun ComposeContentTestRule.retry(loads: () -> Int) {
    val before = loads()
    onNodeWithText(RETRY).performClick()
    waitUntil(5_000L) { loads() > before }
    waitForIdle()
}
