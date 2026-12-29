package com.example.internetapi.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.TypedValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.internetapi.R
import com.example.internetapi.api.MediaApiHelper
import com.example.internetapi.models.Account
import com.example.internetapi.models.MediaRegisterRequest
import com.example.internetapi.models.MediaType
import com.example.internetapi.models.MediaTypeRequest
import com.example.internetapi.models.MediaUsage
import com.example.internetapi.models.MonthBudget
import com.example.internetapi.repository.MediaRepository
import com.example.internetapi.ui.theme.InternetApiTheme
import com.example.internetapi.ui.viewModel.MediaViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.Response
import java.math.BigDecimal
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs

private const val WAIT = 5_000L

/** The swipe-to-delete readings, on a fake API helper, so nothing is removed from a server. */
@RunWith(AndroidJUnit4::class)
class SwipeBackgroundTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val media = CosmeticMedia()

    @Test
    fun atRest_nothingOfTheDeleteBackgroundShows() {
        showReadings()

        assertEquals("Pink pixels around the cards", 0, pinkPixels())
    }

    @Test
    fun whileSwiped_theDeleteBackgroundShows_andAfterwardsItIsGone() {
        showReadings()

        listOf(1f, -1f).forEach { direction ->
            val card = composeRule.onNodeWithText(MONTH)
            var distance = 0f
            card.performTouchInput {
                distance = 120.dp.toPx() * direction
                down(center)
                moveBy(Offset(distance, 0f))
            }
            composeRule.waitForIdle()

            val shown = pinkPixels()
            // Taken back before the finger is lifted, so nothing is dismissed.
            card.performTouchInput {
                moveBy(Offset(-distance, 0f))
                // At rest when lifted, so the way back is not read as a fling.
                advanceEventTime(500)
                up()
            }
            composeRule.waitForIdle()

            assertTrue("Only $shown pink pixels while swiped by $distance", shown > 1_000)
        }

        assertEquals(emptyList<Int>(), media.removed.toList())
        assertEquals("Pink pixels after the swipe was taken back", 0, pinkPixels())
    }

    /** Pixels of the pink background (0xFFFFE0E0), also when a card's shadow darkens it. */
    private fun pinkPixels(): Int {
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        return bitmap.pixels().count {
            val red = Color.red(it)
            val green = Color.green(it)
            red >= 200 && red - green >= 20 && abs(green - Color.blue(it)) <= 4
        }
    }

    private fun showReadings() {
        val viewModel = MediaViewModel(MediaRepository(media))
        composeRule.setContent {
            InternetApiTheme(darkTheme = false) {
                MediaDetailsScreen(
                    viewModel = viewModel,
                    mediaTypeId = 3,
                    title = "Water",
                    failedToLoadMessage = "Load failed",
                    failedToAddMessage = "Add failed",
                    failedToRemoveMessage = "Remove failed",
                    removedMessage = "Removed"
                )
            }
        }
        composeRule.waitUntil(WAIT) { composeRule.onAllNodesWithText(MONTH).fetchSemanticsNodes().isNotEmpty() }
        composeRule.waitForIdle()
    }

    private companion object {
        const val MONTH = "Listopad 2026"
    }
}

/** The dialog which adds a media type, on a fake API helper. */
@RunWith(AndroidJUnit4::class)
class AddMediaTypeDialogTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun title_isApartFromTheField() {
        val viewModel = MediaViewModel(MediaRepository(CosmeticMedia()))
        composeRule.setContent {
            InternetApiTheme(darkTheme = false) { MediaScreen(viewModel = viewModel, onOpenDetails = {}) }
        }
        composeRule.onNodeWithContentDescription(context.getString(R.string.add_action)).performClick()
        composeRule.waitForIdle()

        val title = composeRule
            .onNode(hasText(context.getString(R.string.dialog_title_add_new_media_type)) and hasAnyAncestor(isDialog()))
            .fetchSemanticsNode()
        val field = composeRule.onNode(hasSetTextAction() and hasAnyAncestor(isDialog())).fetchSemanticsNode()

        val gap = field.boundsInRoot.top - title.boundsInRoot.bottom
        val required = with(composeRule.density) { 8.dp.toPx() }
        assertTrue("$gap px between the title and the field, $required required", gap >= required - 1)
    }
}

/**
 * The status bar has the theme's colorPrimaryVariant on every screen, read from a screenshot.
 * The activities are the real ones; they only read, and no server is needed.
 */
@RunWith(AndroidJUnit4::class)
class StatusBarColorTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun mainScreen_light() = assertStatusBar(night = false, listOf(intent(MainActivity::class.java)))

    @Test
    fun mainScreen_dark() = assertStatusBar(night = true, listOf(intent(MainActivity::class.java)))

    @Test
    fun actionBarScreens_light() = assertStatusBar(night = false, actionBarScreens())

    @Test
    fun actionBarScreens_dark() = assertStatusBar(night = true, actionBarScreens())

    private fun assertStatusBar(night: Boolean, screens: List<Intent>) {
        // "Night mode: yes", "no" or "auto".
        val before = shell("cmd uimode night").substringAfter(':').trim()
        val wrong = mutableListOf<String>()
        try {
            shell("cmd uimode night ${if (night) "yes" else "no"}")
            screens.forEach { screen ->
                ActivityScenario.launch<Activity>(screen).use { scenario ->
                    if (screen.component!!.className == AccountOutcomeRegisterActivity::class.java.name) {
                        // Its dialog dims the whole screen behind it, the status bar too.
                        composeRule.cancelDialog(context.getString(R.string.cancel))
                    }
                    difference(scenario, night)?.let {
                        wrong += "${screen.component!!.className.substringAfterLast('.')}: $it"
                    }
                }
            }
        } finally {
            shell("cmd uimode night $before")
        }
        assertTrue("Wrong status bar colour: ${wrong.joinToString()}", wrong.isEmpty())
    }

    private fun ComposeTestRule.cancelDialog(cancel: String) {
        val button = hasText(cancel) and hasClickAction() and hasAnyAncestor(isDialog())
        waitUntil(WAIT) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        onNode(button).performClick()
        waitForIdle()
    }

    /** Null once the status bar has the right colour, otherwise what it had after a while. */
    private fun difference(scenario: ActivityScenario<Activity>, night: Boolean): String? {
        var expected = 0
        var height = 0
        scenario.onActivity { activity ->
            val mode = activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            assertEquals("Theme of the screen", night, mode == Configuration.UI_MODE_NIGHT_YES)
            val value = TypedValue()
            val attribute = activity.resources.getIdentifier("colorPrimaryVariant", "attr", activity.packageName)
            assertTrue(activity.theme.resolveAttribute(attribute, value, true))
            expected = value.data
            height = ViewCompat.getRootWindowInsets(activity.window.decorView)!!
                .getInsets(WindowInsetsCompat.Type.statusBars()).top
        }
        assertTrue("No status bar", height > 0)

        composeRule.waitForIdle()
        val end = SystemClock.uptimeMillis() + 3_000L
        SystemClock.sleep(700L)
        while (true) {
            val screenshot = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
                .copy(Bitmap.Config.ARGB_8888, false)
            // The clock and the icons cover a small part of the bar, its last row none of it.
            val bar = Bitmap.createBitmap(screenshot, 0, 0, screenshot.width, height).pixels()
            val lastRow = Bitmap.createBitmap(screenshot, 0, height - 1, screenshot.width, 1).pixels()
            if (bar.share(expected) > 0.7 && lastRow.share(expected) > 0.95) return null
            if (SystemClock.uptimeMillis() > end) {
                val common = bar.toList().groupingBy { it }.eachCount().maxByOrNull { it.value }!!.key
                return "${hex(common)} instead of ${hex(expected)}"
            }
            SystemClock.sleep(200L)
        }
    }

    private fun IntArray.share(expected: Int): Double = count {
        abs(Color.red(it) - Color.red(expected)) <= 4 &&
            abs(Color.green(it) - Color.green(expected)) <= 4 &&
            abs(Color.blue(it) - Color.blue(expected)) <= 4
    }.toDouble() / size

    private fun hex(color: Int) = "#%06X".format(color and 0xFFFFFF)

    /** Waits for the command to end and returns what it printed. */
    private fun shell(command: String): String {
        val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes().decodeToString() }
    }

    private fun actionBarScreens(): List<Intent> = listOf(
        intent(SettingsActivity::class.java),
        intent(AccountActivity::class.java),
        accountIntent(AccountDetailsActivity::class.java),
        accountIntent(AccountIncomeDetails::class.java),
        accountIntent(AccountOutcomeDetails::class.java),
        intent(AccountOutcomeRegisterActivity::class.java)
            .putExtra("accountId", 1)
            .putExtra("accountName", "Main"),
        intent(AccountUpdateActivity::class.java).putExtra(
            "account",
            Account(1, "Main", BigDecimal("100.00"), BigDecimal("20.00"), BigDecimal("50.00"))
        ),
        intent(InvoiceDetailsActivity::class.java).putExtra("invoiceId", 1L),
        intent(BudgetActivity::class.java),
        intent(UpdateBudgetActivity::class.java).putExtra(
            "budget",
            MonthBudget(1, "Food", BigDecimal("120.00"), BigDecimal("300.00"), 40)
        ),
        intent(DepositActivity::class.java),
        intent(BondActivity::class.java),
        intent(ChartActivity::class.java),
        intent(MediaActivity::class.java),
        intent(MediaDetailsActivity::class.java).putExtra("mediaId", 1).putExtra("name", "Water"),
        intent(CategoryActivity::class.java),
        intent(CategoryDetailsActivity::class.java).putExtra("categoryId", 1).putExtra("name", "Food")
    )

    private fun intent(activity: Class<out Activity>) = Intent(context, activity)

    private fun accountIntent(activity: Class<out Activity>) = intent(activity)
        .putExtra("accountId", 1)
        .putExtra("name", "Main")
        .putExtra("income", "100.00")
        .putExtra("outcome", "20.00")
}

private fun Bitmap.pixels(): IntArray =
    IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }

private class CosmeticMedia : MediaApiHelper {
    val removed = CopyOnWriteArrayList<Int>()

    private val usages = listOf(
        MediaUsage(3, 2026, 12, BigDecimal("130.5")),
        MediaUsage(2, 2026, 11, BigDecimal("110.0"))
    )

    override suspend fun getMediaTypes(): Response<List<MediaType>> =
        Response.success(listOf(MediaType(3, "Water")))

    override suspend fun addNewMediaType(mediaTypeRequest: MediaTypeRequest): Response<MediaType> =
        Response.success(MediaType(4, mediaTypeRequest.mediaName))

    override suspend fun getMediaUsageByType(mediaTypeId: Int): Response<List<MediaUsage>> =
        Response.success(usages)

    override suspend fun addMediaUsageEntry(mediaUsageRequest: MediaRegisterRequest): Response<List<MediaUsage>> =
        Response.success(usages)

    override suspend fun removeMediaUsageItem(id: Int): Response<Void> {
        removed += id
        return Response.success(null)
    }
}
