package com.example.internetapi.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Rect
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.internetapi.R
import com.example.internetapi.models.Account
import com.example.internetapi.models.MonthBudget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.math.BigDecimal

/**
 * No content of any screen may be covered by the status bar, the action bar, the navigation bar
 * or the keyboard. Positions are measured on screen, so it does not matter how a screen keeps
 * clear of them.
 *
 * The activities are the real ones. They only read, and no server is needed: loading and error
 * states are content too. Without data only some screens reach the bottom (the settings button,
 * the add buttons, the forms); the others are still scrolled to their end.
 */
@RunWith(AndroidJUnit4::class)
class EdgeToEdgeTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun main() = assertContentClear(intent(MainActivity::class.java))

    @Test
    fun settings() = assertContentClear(intent(SettingsActivity::class.java))

    @Test
    fun accounts() = assertContentClear(intent(AccountActivity::class.java))

    @Test
    fun accountDetails() = assertContentClear(accountIntent(AccountDetailsActivity::class.java))

    @Test
    fun accountIncome() = assertContentClear(accountIntent(AccountIncomeDetails::class.java))

    @Test
    fun accountOutcome() = assertContentClear(accountIntent(AccountOutcomeDetails::class.java))

    @Test
    fun newExpense() = assertContentClear(
        intent(AccountOutcomeRegisterActivity::class.java)
            .putExtra("accountId", 1)
            .putExtra("accountName", "Main")
    )

    @Test
    fun accountUpdate() = assertContentClear(
        intent(AccountUpdateActivity::class.java).putExtra(
            "account",
            Account(1, "Main", BigDecimal("100.00"), BigDecimal("20.00"), BigDecimal("50.00"))
        )
    )

    @Test
    fun invoiceDetails() = assertContentClear(
        intent(InvoiceDetailsActivity::class.java)
            .putExtra("invoiceId", 1L)
            .putExtra("shopName", "Shop")
            .putExtra("date", "2026-01-15")
    )

    @Test
    fun budget() = assertContentClear(intent(BudgetActivity::class.java))

    @Test
    fun budgetUpdate() = assertContentClear(
        intent(UpdateBudgetActivity::class.java).putExtra(
            "budget",
            MonthBudget(
                budgetId = 1,
                category = "Food",
                spent = BigDecimal("120.00"),
                planned = BigDecimal("300.00"),
                percentage = 40
            )
        )
    )

    @Test
    fun deposits() = assertContentClear(intent(DepositActivity::class.java))

    @Test
    fun bonds() = assertContentClear(intent(BondActivity::class.java))

    @Test
    fun charts() = assertContentClear(intent(ChartActivity::class.java))

    @Test
    fun media() = assertContentClear(intent(MediaActivity::class.java))

    @Test
    fun mediaDetails() = assertContentClear(
        intent(MediaDetailsActivity::class.java).putExtra("mediaId", 1).putExtra("name", "Water")
    )

    @Test
    fun categories() = assertContentClear(intent(CategoryActivity::class.java))

    @Test
    fun categoryDetails() = assertContentClear(
        intent(CategoryDetailsActivity::class.java).putExtra("categoryId", 1).putExtra("name", "Food")
    )

    @Test
    fun settings_withKeyboard_keepsFieldAndButtonVisible() {
        ActivityScenario.launch<Activity>(intent(SettingsActivity::class.java)).use { scenario ->
            showKeyboard(scenario, hasSetTextAction())

            eventually {
                val safe = safeArea(scenario)
                assertInside(safe, "field", composeRule.onNode(hasSetTextAction()).fetchSemanticsNode())
                assertInside(safe, "save", composeRule.onNodeWithText(string(R.string.save)).fetchSemanticsNode())
            }
        }
    }

    @Test
    fun depositForm_saveButtonIsClearOfTheNavigationBar() =
        assertFormButtonClear(DepositActivity::class.java, R.string.deposit_add)

    @Test
    fun depositForm_withKeyboard_saveButtonCanBeReached() =
        assertFormButtonReachableWithKeyboard(DepositActivity::class.java, R.string.deposit_add, R.string.deposit_name)

    @Test
    fun bondForm_saveButtonIsClearOfTheNavigationBar() =
        assertFormButtonClear(BondActivity::class.java, R.string.bond_add)

    @Test
    fun bondForm_withKeyboard_saveButtonCanBeReached() =
        assertFormButtonReachableWithKeyboard(BondActivity::class.java, R.string.bond_add, R.string.bond_quantity)

    @Test
    fun main_light_navigationBarShowsTheApp() = assertNavigationBar(MainActivity::class.java, night = false)

    @Test
    fun main_dark_navigationBarShowsTheApp() = assertNavigationBar(MainActivity::class.java, night = true)

    @Test
    fun settings_light_navigationBarShowsTheApp() = assertNavigationBar(SettingsActivity::class.java, night = false)

    @Test
    fun settings_dark_navigationBarShowsTheApp() = assertNavigationBar(SettingsActivity::class.java, night = true)

    /**
     * With three buttons the system draws its own scrim behind the navigation bar, which may hide
     * the buttons, unless the window turns it off. The icons then have to suit the app's background.
     */
    private fun assertNavigationBar(activity: Class<out Activity>, night: Boolean) {
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM)
        // "Night mode: yes", "no" or "auto".
        val before = shell("cmd uimode night").substringAfter(':').trim()
        try {
            shell("cmd uimode night ${if (night) "yes" else "no"}")
            ActivityScenario.launch<Activity>(intent(activity)).use { scenario ->
                eventually {
                    scenario.onActivity {
                        val mode = it.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                        assertEquals("Theme of the screen", night, mode == Configuration.UI_MODE_NIGHT_YES)
                        assertFalse(
                            "The system scrim is drawn behind the navigation bar",
                            it.window.isNavigationBarContrastEnforced
                        )
                        assertEquals(
                            "Dark navigation bar icons",
                            !night,
                            WindowCompat.getInsetsController(it.window, it.window.decorView)
                                .isAppearanceLightNavigationBars
                        )
                    }
                }
            }
        } finally {
            shell("cmd uimode night $before")
        }
    }

    /** Waits for the command to end and returns what it printed. */
    private fun shell(command: String): String {
        val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes().decodeToString() }
    }

    private fun assertFormButtonClear(activity: Class<out Activity>, addLabel: Int) {
        ActivityScenario.launch<Activity>(intent(activity)).use { scenario ->
            openForm(addLabel)

            eventually {
                val save = composeRule.onNodeWithText(string(R.string.save))
                save.performScrollTo()
                composeRule.waitForIdle()
                assertInside(safeArea(scenario), "save", save.fetchSemanticsNode())
            }
        }
    }

    private fun assertFormButtonReachableWithKeyboard(activity: Class<out Activity>, addLabel: Int, field: Int) {
        ActivityScenario.launch<Activity>(intent(activity)).use { scenario ->
            openForm(addLabel)
            showKeyboard(scenario, hasSetTextAction() and hasText(string(field)))

            eventually {
                val save = composeRule.onNodeWithText(string(R.string.save))
                save.performScrollTo()
                composeRule.waitForIdle()
                assertInside(safeArea(scenario), "save", save.fetchSemanticsNode())
            }
        }
    }

    private fun openForm(addLabel: Int) {
        composeRule.onNodeWithContentDescription(string(addLabel)).performClick()
        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodes(hasText(string(R.string.save))).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** Taps the first field which [matcher] finds and waits for the soft keyboard. */
    private fun showKeyboard(scenario: ActivityScenario<Activity>, matcher: SemanticsMatcher) {
        val field = composeRule.onNode(matcher)
        field.performClick()
        field.assertIsFocused()
        composeRule.waitUntil(10_000L) { keyboardHeight(scenario) > 0 }
        composeRule.waitForIdle()
    }

    private fun keyboardHeight(scenario: ActivityScenario<Activity>): Int {
        var height = 0
        scenario.onActivity {
            val insets = ViewCompat.getRootWindowInsets(it.window.decorView)!!
            if (insets.isVisible(WindowInsetsCompat.Type.ime())) {
                height = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            }
        }
        return height
    }

    private val vertical = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and
        SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy)

    /** The screen at launch, then with everything which scrolls vertically moved to its end. */
    private fun assertContentClear(intent: Intent) {
        ActivityScenario.launch<Activity>(intent).use { scenario ->
            eventually {
                assertActionBarTitleBelowStatusBar(scenario)
                val safe = safeArea(scenario)
                val nodes = visibleContent()
                assertTrue("No content on screen", nodes.isNotEmpty())
                assertAllInside(safe, nodes)
                assertScrollingStartsBelowTopBars(safe)
            }

            scrollToEnd()

            eventually {
                // Only the bottom: what has been scrolled up is cut off by its own container.
                val safe = safeArea(scenario).apply { top = 0 }
                assertAllInside(safe, visibleContent())
            }
        }
    }

    /**
     * Without data a list may show nothing near its top, so its own top edge is checked too:
     * what the server returns will start there.
     */
    private fun assertScrollingStartsBelowTopBars(safe: Rect) {
        composeRule.onAllNodes(vertical).fetchSemanticsNodes().forEach {
            val top = it.boundsOnScreen.top
            assertTrue("Scrolled area starts at y=$top, free area at y=${safe.top}", top >= safe.top - 1)
        }
    }

    private fun scrollToEnd() {
        val count = composeRule.onAllNodes(vertical).fetchSemanticsNodes().size
        repeat(count) { index ->
            composeRule.onAllNodes(vertical)[index]
                .performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 100_000f) }
        }
        composeRule.waitForIdle()
    }

    /** Texts, fields, icons with a description and everything which can be tapped. */
    private fun visibleContent(): List<SemanticsNode> {
        val content = SemanticsMatcher("content") { node ->
            val config = node.config
            config.getOrNull(SemanticsProperties.Text) != null ||
                config.getOrNull(SemanticsProperties.EditableText) != null ||
                config.getOrNull(SemanticsProperties.ContentDescription) != null ||
                config.getOrNull(SemanticsActions.OnClick) != null
        }
        return composeRule.onAllNodes(content, useUnmergedTree = true).fetchSemanticsNodes()
            // Scrolled out of its container.
            .filterNot { it.boundsInWindow.isEmpty }
    }

    /** The part of the screen which no bar and no keyboard covers, in pixels of the screen. */
    private fun safeArea(scenario: ActivityScenario<Activity>): Rect {
        val safe = Rect()
        scenario.onActivity { activity ->
            val decor = activity.window.decorView
            val insets = ViewCompat.getRootWindowInsets(decor)!!
            val covered = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                    WindowInsetsCompat.Type.displayCutout() or
                    WindowInsetsCompat.Type.ime()
            )
            val window = onScreen(decor)
            safe.set(
                window.left + covered.left,
                window.top + covered.top,
                window.right - covered.right,
                window.bottom - covered.bottom
            )
            actionBar(activity)?.let { safe.top = maxOf(safe.top, onScreen(it).bottom) }
        }
        return safe
    }

    private fun assertActionBarTitleBelowStatusBar(scenario: ActivityScenario<Activity>) {
        scenario.onActivity { activity ->
            val bar = actionBar(activity) ?: return@onActivity
            val statusBar = ViewCompat.getRootWindowInsets(activity.window.decorView)!!
                .getInsets(WindowInsetsCompat.Type.statusBars()).top
            titles(bar).forEach {
                val top = onScreen(it).top
                assertTrue("Action bar title \"${it.text}\" at $top is under the status bar ($statusBar)", top >= statusBar)
            }
        }
    }

    /** The window action bar, of AppCompat or of the platform, if one is shown. */
    private fun actionBar(activity: Activity): View? =
        listOf(activity.packageName, "android")
            .map { activity.resources.getIdentifier("action_bar_container", "id", it) }
            .filter { it != 0 }
            .mapNotNull { activity.window.decorView.findViewById<View>(it) }
            .firstOrNull { it.isShown && it.height > 0 }

    private fun titles(view: View): List<TextView> = when {
        !view.isShown -> emptyList()
        view is TextView -> listOf(view)
        view is ViewGroup -> (0 until view.childCount).flatMap { titles(view.getChildAt(it)) }
        else -> emptyList()
    }

    private fun onScreen(view: View): Rect {
        val location = IntArray(2)
        view.getLocationOnScreen(location)
        return Rect(location[0], location[1], location[0] + view.width, location[1] + view.height)
    }

    private fun assertAllInside(safe: Rect, nodes: List<SemanticsNode>) {
        val covered = nodes.filterNot { isInside(safe, it) }
        assertTrue(
            "Covered content, free area is y=${safe.top}..${safe.bottom}: " +
                covered.joinToString { "${name(it)} at y=${it.boundsOnScreen.top}..${it.boundsOnScreen.bottom}" },
            covered.isEmpty()
        )
    }

    private fun assertInside(safe: Rect, what: String, node: SemanticsNode) {
        val bounds = node.boundsOnScreen
        // The whole height, so that a part cut off by the container does not pass.
        assertTrue(
            "$what at y=${bounds.top}..${bounds.bottom} (height ${node.size.height}), " +
                "free area is y=${safe.top}..${safe.bottom}",
            isInside(safe, node) && bounds.height >= node.size.height - 1
        )
    }

    /** The visible bounds on the screen, also of a node in a window of its own, such as a dialog. */
    private val SemanticsNode.boundsOnScreen
        get() = boundsInWindow.translate(positionOnScreen - positionInWindow)

    private fun isInside(safe: Rect, node: SemanticsNode): Boolean {
        val bounds = node.boundsOnScreen
        return bounds.top >= safe.top - 1 && bounds.bottom <= safe.bottom + 1 &&
            bounds.left >= safe.left - 1 && bounds.right <= safe.right + 1
    }

    private fun name(node: SemanticsNode): String =
        node.config.getOrNull(SemanticsProperties.Text)?.joinToString()
            ?: node.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
            ?: node.config.getOrNull(SemanticsProperties.EditableText)?.text
            ?: "clickable"

    /** Repeats [assertion], as the window, the insets and the keyboard need a while to settle. */
    private fun eventually(assertion: () -> Unit) {
        val end = SystemClock.uptimeMillis() + 3_000L
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        SystemClock.sleep(500L)
        while (true) {
            composeRule.waitForIdle()
            try {
                assertion()
                return
            } catch (failure: AssertionError) {
                if (SystemClock.uptimeMillis() > end) throw failure
                SystemClock.sleep(200L)
            }
        }
    }

    private fun intent(activity: Class<out Activity>) = Intent(context, activity)

    private fun accountIntent(activity: Class<out Activity>) = intent(activity)
        .putExtra("accountId", 1)
        .putExtra("name", "Main")
        .putExtra("income", "100.00")
        .putExtra("outcome", "20.00")

    private fun string(id: Int) = context.getString(id)
}
