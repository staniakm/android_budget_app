package com.example.internetapi.ui

import android.view.KeyEvent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.geometry.Offset
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.internetapi.R
import com.example.internetapi.api.CategoryApiHelper
import com.example.internetapi.api.MediaApiHelper
import com.example.internetapi.config.formatMoney
import com.example.internetapi.config.formatQuantity
import com.example.internetapi.global.MonthSelector
import com.example.internetapi.models.Assortment
import com.example.internetapi.models.AssortmentCategoryRequest
import com.example.internetapi.models.CategoryName
import com.example.internetapi.models.Category
import com.example.internetapi.models.CategoryDetails
import com.example.internetapi.models.MediaRegisterRequest
import com.example.internetapi.models.MediaType
import com.example.internetapi.models.MediaTypeRequest
import com.example.internetapi.models.MediaUsage
import com.example.internetapi.repository.CategoryRepository
import com.example.internetapi.repository.MediaRepository
import com.example.internetapi.ui.viewModel.CategoryViewModel
import com.example.internetapi.ui.viewModel.MediaViewModel
import kotlinx.coroutines.CompletableDeferred
import okhttp3.ResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.Response
import java.math.BigDecimal
import java.time.LocalDate
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs

private const val WAIT = 5_000L
private const val ADD = "Dodaj"
private const val MORE_ACTIONS = "Więcej"
private const val NO_DATA = "Brak kategorii"
private const val NO_PURCHASES = "Brak zakupów w tym miesiącu"
private const val NO_MEDIA_TYPES = "Brak rodzajów mediów. Dodaj pierwszy przyciskiem +."
private const val NO_READINGS = "Brak odczytów. Dodaj pierwszy przyciskiem +."
private const val CHANGE = "Zmień kategorię"
private const val CHOOSE = "Wybierz kategorię"
private const val NOTE = "Przeniesie też wcześniejsze zakupy tego produktu."

private fun ComposeContentTestRule.awaitText(value: String) {
    waitUntil(WAIT) { onAllNodesWithText(value).fetchSemanticsNodes().isNotEmpty() }
}

private fun amount(value: String) = formatMoney(BigDecimal(value))

private fun <T> loadError(): Response<T> =
    Response.error(500, ResponseBody.create(null, """{"code":"INTERNAL_ERROR","message":"Down"}"""))

/** The category list, on a fake API helper, so no server is contacted. */
@RunWith(AndroidJUnit4::class)
class CategoryScreenLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val categories = FakeCategories()
    private val opened = CopyOnWriteArrayList<Int>()

    @Before
    fun resetMonth() {
        MonthSelector.month = 0
    }

    @After
    fun restoreMonth() {
        MonthSelector.month = 0
    }

    @Test
    fun card_showsNameAndLabelledSumsWithoutAHeading() {
        openScreen()
        composeRule.awaitText("Food")

        listOf("Food", "Miesiąc", amount("12.50"), "Rok", amount("300.00")).forEach {
            composeRule.onNodeWithText(it, useUnmergedTree = true).assertIsDisplayed()
        }
        composeRule.onNodeWithText("Kategorie").assertDoesNotExist()
        composeRule.onNodeWithText("Ostatni miesiąc", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText(NO_DATA).assertDoesNotExist()
    }

    @Test
    fun eachCard_hasTheBadgeOfItsCategory() {
        val names = listOf("Food", "PALIWO")
        categories.items = names.mapIndexed { i, name -> Category(4 + i, name, BigDecimal.ONE, BigDecimal.TEN) }
        openScreen()
        composeRule.awaitText("PALIWO")

        names.forEach { name ->
            composeRule.onNode(
                hasClickAction() and hasAnyDescendant(hasText(name)) and
                    hasAnyDescendant(hasTestTag("category-badge-$name")),
                useUnmergedTree = true
            ).assertExists()
            composeRule.onNodeWithTag("category-badge-$name", useUnmergedTree = true).assertIsDisplayed()
        }
        // The letter of a category without an icon is not read as a text.
        composeRule.onNodeWithText("F", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun cardTap_opensTheCategory() {
        openScreen()
        composeRule.awaitText("Food")

        composeRule.onNodeWithText("Food").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(4), opened.toList())
    }

    @Test
    fun emptyList_isToldOnlyInTheContent() {
        categories.items = emptyList()
        openScreen()
        composeRule.awaitText(NO_DATA)
        composeRule.waitForIdle()

        // A snackbar would be a second node with this text.
        assertEquals(1, composeRule.onAllNodesWithText(NO_DATA).fetchSemanticsNodes().size)
    }

    @Test
    fun loadingAndFailure_doNotSayTheListIsEmpty() {
        val gate = CompletableDeferred<Unit>().also { categories.gate = it }
        categories.failure = true
        openScreen()
        composeRule.onNodeWithText(NO_DATA).assertDoesNotExist()

        gate.complete(Unit)

        composeRule.awaitText("Nie udało się wczytać kategorii")
        composeRule.onNodeWithText(NO_DATA).assertDoesNotExist()
    }

    @Test
    fun loadError_staysWithRetryUntilALoadSucceeds() {
        val message = "Nie udało się wczytać kategorii"
        categories.failure = true
        openScreen()
        composeRule.awaitLoadError(message)
        composeRule.onNodeWithText(NO_DATA).assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Poprzedni").assertIsDisplayed()

        // Another failure shows the error again.
        composeRule.retry { categories.loads }
        composeRule.awaitLoadError(message)

        val gate = CompletableDeferred<Unit>().also { categories.gate = it }
        categories.failure = false
        composeRule.retry { categories.loads }
        composeRule.assertNoLoadError(message)

        gate.complete(Unit)
        composeRule.awaitText("Food")
        composeRule.assertNoLoadError(message)
    }

    @Test
    fun monthChange_reloadsAndDropsTheError() {
        categories.failure = true
        openScreen()
        composeRule.awaitLoadError("Nie udało się wczytać kategorii")

        categories.failure = false
        composeRule.onNodeWithContentDescription("Poprzedni").performClick()

        composeRule.awaitText("Food")
        composeRule.assertNoLoadError("Nie udało się wczytać kategorii")
    }

    private fun openScreen() {
        val viewModel = CategoryViewModel(CategoryRepository(categories))
        composeRule.setContent {
            MaterialTheme { CategoryScreen(viewModel = viewModel, onOpenDetails = { opened += it.id }) }
        }
        composeRule.waitUntil(WAIT) { categories.loads > 0 }
    }
}

/** The items of one category, on a fake API helper. */
@RunWith(AndroidJUnit4::class)
class CategoryDetailsScreenLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val categories = FakeCategories().apply {
        items = listOf(
            Category(4, "Food", BigDecimal("12.50"), BigDecimal("300.00")),
            Category(5, "Transport", BigDecimal("1.00"), BigDecimal("2.00")),
            Category(6, "Chemia", BigDecimal("3.00"), BigDecimal("4.00"))
        )
    }

    @Test
    fun rows_showNameAndPrice() {
        openScreen()

        listOf("Bread" to "4.20", "Milk" to "3.10").forEach { (name, price) ->
            fun centre(text: String) =
                composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.center.y
            assertTrue(name, abs(centre(name) - centre(amount(price))) < composeRule.density.density * 24)
        }
        composeRule.onNodeWithText("...").assertDoesNotExist()
    }

    @Test
    fun header_showsTheBadgeAndNameOfTheCategoryAboveTheItems() {
        openScreen()

        assertHeader()
        val name = composeRule.onNodeWithText("Food").fetchSemanticsNode().boundsInRoot
        val item = composeRule.onNodeWithText("Bread").fetchSemanticsNode().boundsInRoot
        assertTrue(name.bottom <= item.top)
    }

    @Test
    fun header_staysWhileThereAreNoPurchases() {
        categories.details = emptyList()
        showScreen()
        composeRule.awaitText(NO_PURCHASES)

        assertHeader()
        composeRule.onNodeWithText(NO_PURCHASES).assertIsDisplayed()
    }

    private fun assertHeader() {
        composeRule.onNodeWithText("Food").assertIsDisplayed()
        val name = composeRule.onNodeWithText("Food", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val badge = composeRule.onNodeWithTag("category-badge-Food", useUnmergedTree = true)
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("Badge $badge beside the name $name", badge.center.y > name.top && badge.center.y < name.bottom)
        assertTrue("Badge $badge before the name $name", badge.right <= name.left)
    }

    @Test
    fun moreButton_offersOnlyChangingTheCategory() {
        openScreen()

        composeRule.onAllNodesWithContentDescription(MORE_ACTIONS)[1].assertHasClickAction().performClick()

        composeRule.onNode(hasText(CHANGE) and hasAnyAncestor(isPopup())).assertIsDisplayed()
        composeRule.onNodeWithText("Pokaż wydatki miesiąca").assertDoesNotExist()
        assertEquals(1, composeRule.onAllNodes(hasClickAction() and hasAnyAncestor(isPopup())).fetchSemanticsNodes().size)
    }

    @Test
    fun changeCategory_opensItsDialogForThatItem() {
        openScreen()

        composeRule.onAllNodesWithContentDescription(MORE_ACTIONS)[1].performClick()
        composeRule.onNodeWithText("Zmień kategorię").performClick()
        composeRule.waitForIdle()

        composeRule.onNode(isPopup()).assertDoesNotExist()
        composeRule.onNode(hasText("Milk") and hasAnyAncestor(isDialog())).assertIsDisplayed()
    }

    @Test
    fun dialog_hasNothingSelectedAndExplainsTheEffect() {
        openScreen()

        openDialogForMilk()

        composeRule.onNode(categoryField()).assertIsDisplayed()
        assertEquals("", fieldText())
        composeRule.onNodeWithText(CHOOSE).assertDoesNotExist()
        composeRule.onNode(inDialog(NOTE)).assertIsDisplayed()
        composeRule.onNode(inDialog("OK")).assertIsNotEnabled()
        listOf("Food", "Transport", "Chemia").forEach { composeRule.onNode(inDialog(it)).assertDoesNotExist() }
    }

    @Test
    fun dialog_offersEveryCategoryButTheCurrentOne() {
        openScreen()
        openDialogForMilk()

        composeRule.onNode(categoryField()).performClick()

        listOf("Transport", "Chemia").forEach { composeRule.onNode(inPopup(it)).assertIsDisplayed() }
        composeRule.onNode(inPopup("Food")).assertDoesNotExist()
    }

    @Test
    fun field_opensTheListWhereverItIsTapped() {
        openScreen()
        openDialogForMilk()

        listOf(0.05f, 0.5f, 0.95f).forEach { x ->
            composeRule.onNode(categoryField()).performTouchInput { click(Offset(width * x, centerY)) }
            composeRule.waitForIdle()
            composeRule.onNode(inPopup("Transport")).assertIsDisplayed()
            // Not Espresso: the focused window is the popup, which it cannot pick as a root.
            InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
            composeRule.waitUntil(WAIT) { composeRule.onAllNodes(isPopup()).fetchSemanticsNodes().isEmpty() }
            composeRule.onNode(isPopup()).assertDoesNotExist()
            composeRule.onNode(categoryField()).assertIsDisplayed()
        }
    }

    @Test
    fun listItems_haveTheBadgesOfTheirCategories() {
        openScreen()
        openDialogForMilk()

        composeRule.onNode(categoryField()).performClick()

        listOf("Transport", "Chemia").forEach { name ->
            composeRule.onNode(
                hasClickAction() and hasAnyDescendant(hasText(name)) and
                    hasAnyDescendant(hasTestTag("category-badge-$name")) and hasAnyAncestor(isPopup()),
                useUnmergedTree = true
            ).assertExists()
        }
    }

    @Test
    fun dialog_keepsTheServerOrderAndAsksForNoMonthSums() {
        openScreen()
        openDialogForMilk()

        composeRule.onNode(categoryField()).performClick()

        fun top(name: String) = composeRule.onNode(inPopup(name)).fetchSemanticsNode().positionInRoot.y
        assertTrue(top("Transport") < top("Chemia"))
        assertEquals(1, categories.allLoads)
        assertEquals(0, categories.loads)
    }

    @Test
    fun choosingACategory_enablesOk() {
        openScreen()
        openDialogForMilk()

        choose("Transport")

        assertEquals("Transport", fieldText())
        composeRule.onNode(isPopup()).assertDoesNotExist()
        composeRule.onNode(inDialog("OK")).assertIsEnabled()
        assertTrue(categories.changes.isEmpty())
    }

    @Test
    fun noOtherCategory_isSaidAndOkStaysDisabled() {
        categories.items = listOf(Category(4, "Food", BigDecimal("12.50"), BigDecimal("300.00")))
        openScreen()

        openDialogForMilk()

        composeRule.awaitText("Brak innych kategorii")
        composeRule.onNode(categoryField()).assertDoesNotExist()
        composeRule.onNode(inDialog("OK")).assertIsNotEnabled()
    }

    @Test
    fun ok_sendsOnceThenConfirmsAndReloadsTheItems() {
        val gate = CompletableDeferred<Unit>().also { categories.changeGate = it }
        openScreen()
        openDialogForMilk()
        choose("Transport")
        val loadsBefore = categories.detailLoads

        composeRule.onNodeWithText("OK").performClick()
        composeRule.waitUntil(WAIT) { categories.changes.isNotEmpty() }
        // A second tap while the request is pending, if the button is still there.
        if (composeRule.onAllNodesWithText("OK").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithText("OK").performClick()
        }
        composeRule.waitForIdle()
        gate.complete(Unit)

        composeRule.awaitText("Zmieniono kategorię")
        composeRule.waitUntil(WAIT) { composeRule.onAllNodesWithText("Milk").fetchSemanticsNodes().isEmpty() }
        composeRule.onNodeWithText("Bread").assertIsDisplayed()
        composeRule.onNode(isDialog()).assertDoesNotExist()
        assertEquals(listOf(AssortmentCategoryRequest(id = 2L, categoryId = 5L)), categories.changes.toList())
        assertTrue(categories.detailLoads > loadsBefore)
    }

    @Test
    fun failedChange_isToldAndTheListStays() {
        categories.changeFailure = true
        openScreen()
        openDialogForMilk()
        choose("Transport")

        composeRule.onNodeWithText("OK").performClick()

        composeRule.awaitText("Nie udało się zmienić kategorii")
        listOf("Bread", "Milk").forEach { composeRule.onNodeWithText(it).assertIsDisplayed() }
        composeRule.onNodeWithText("Zmieniono kategorię").assertDoesNotExist()
        assertEquals(1, categories.changes.size)
    }

    @Test
    fun cancel_sendsNothing() {
        openScreen()
        openDialogForMilk()
        choose("Transport")

        composeRule.onNodeWithText("Anuluj").performClick()
        composeRule.waitForIdle()

        composeRule.onNode(isDialog()).assertDoesNotExist()
        composeRule.onNodeWithText("Milk").assertIsDisplayed()
        assertTrue(categories.changes.isEmpty())
    }

    @Test
    fun noPurchases_isSaidOnlyOnceTheyAreLoaded() {
        val gate = CompletableDeferred<Unit>().also { categories.detailsGate = it }
        categories.details = emptyList()
        showScreen()
        composeRule.onNodeWithText(NO_PURCHASES).assertDoesNotExist()

        gate.complete(Unit)

        composeRule.awaitText(NO_PURCHASES)
    }

    @Test
    fun failedLoad_doesNotSayThereAreNoPurchases() {
        categories.detailsFailure = true
        showScreen()

        composeRule.awaitText("Nie udało się wczytać szczegółów kategorii")
        composeRule.onNodeWithText(NO_PURCHASES).assertDoesNotExist()
    }

    @Test
    fun loadedPurchases_comeWithoutTheEmptyText() {
        openScreen()

        composeRule.onNodeWithText(NO_PURCHASES).assertDoesNotExist()
    }

    @Test
    fun loadError_staysWithRetryUntilALoadSucceeds() {
        val message = "Nie udało się wczytać szczegółów kategorii"
        categories.detailsFailure = true
        showScreen()
        composeRule.awaitLoadError(message)
        composeRule.onNodeWithText(NO_PURCHASES).assertDoesNotExist()
        composeRule.onNodeWithText("Food").assertIsDisplayed()

        val gate = CompletableDeferred<Unit>().also { categories.detailsGate = it }
        categories.detailsFailure = false
        composeRule.retry { categories.detailLoads }
        composeRule.assertNoLoadError(message)

        gate.complete(Unit)
        composeRule.awaitText("Bread")
        composeRule.assertNoLoadError(message)
    }

    private fun showScreen() {
        val viewModel = CategoryViewModel(CategoryRepository(categories))
        composeRule.setContent {
            MaterialTheme { CategoryDetailsScreen(viewModel = viewModel, categoryId = 4, title = "Food") }
        }
        composeRule.waitUntil(WAIT) { categories.detailLoads > 0 }
        composeRule.waitForIdle()
    }

    private fun inDialog(text: String) = hasText(text) and hasAnyAncestor(isDialog())

    private fun inPopup(text: String) = hasText(text) and hasAnyAncestor(isPopup())

    /** The read-only outlined field which picks the category. */
    private fun categoryField() =
        SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText) and hasText("Kategoria") and
            hasAnyAncestor(isDialog())

    private fun fieldText() =
        composeRule.onNode(categoryField()).fetchSemanticsNode().config[SemanticsProperties.EditableText].text

    private fun openDialogForMilk() {
        composeRule.onAllNodesWithContentDescription(MORE_ACTIONS)[1].performClick()
        composeRule.onNodeWithText(CHANGE).performClick()
        composeRule.waitUntil(WAIT) { categories.allLoads > 0 }
        composeRule.waitForIdle()
    }

    private fun choose(name: String) {
        composeRule.onNode(categoryField()).performClick()
        composeRule.onNode(inPopup(name)).performClick()
        composeRule.waitForIdle()
    }

    private fun openScreen() {
        showScreen()
        composeRule.awaitText("Bread")
        composeRule.waitForIdle()
    }
}

/** The media types, on a fake API helper. */
@RunWith(AndroidJUnit4::class)
class MediaScreenLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val media = FakeMedia()

    @Test
    fun list_hasNoHeadingAndAnAddIcon() {
        val viewModel = MediaViewModel(MediaRepository(media))
        composeRule.setContent { MaterialTheme { MediaScreen(viewModel = viewModel, onOpenDetails = {}) } }
        composeRule.awaitText("Water")

        composeRule.onNodeWithText("Media").assertDoesNotExist()
        composeRule.onNodeWithText("+").assertDoesNotExist()
        composeRule.onNodeWithContentDescription(ADD).assertHasClickAction().performClick()

        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(isDialog())).assertIsDisplayed()
    }

    @Test
    fun addDialog_isConfirmedWithDodaj() {
        showScreen()
        composeRule.awaitText("Water")
        composeRule.onNodeWithContentDescription(ADD).performClick()
        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(isDialog())).performTextReplacement("Gas")

        composeRule.onNode(hasText("OK") and hasAnyAncestor(isDialog())).assertDoesNotExist()
        composeRule.onNode(hasText("Anuluj") and hasAnyAncestor(isDialog())).assertIsDisplayed()
        composeRule.onNode(hasText(ADD) and hasClickAction() and hasAnyAncestor(isDialog())).performClick()

        composeRule.waitUntil(WAIT) { media.addedTypes.isNotEmpty() }
        assertEquals(listOf(MediaTypeRequest("Gas")), media.addedTypes.toList())
    }

    @Test
    fun noTypes_isSaidOnlyOnceTheyAreLoaded() {
        val gate = CompletableDeferred<Unit>().also { media.typesGate = it }
        media.types = emptyList()
        showScreen()
        composeRule.onNodeWithText(NO_MEDIA_TYPES).assertDoesNotExist()

        gate.complete(Unit)

        composeRule.awaitText(NO_MEDIA_TYPES)
        composeRule.waitForIdle()
        // A snackbar would be a second node with this text.
        assertEquals(1, composeRule.onAllNodesWithText(NO_MEDIA_TYPES).fetchSemanticsNodes().size)
    }

    @Test
    fun failedLoad_doesNotSayThereAreNoTypes() {
        media.typesFailure = true
        showScreen()

        composeRule.awaitText(
            InstrumentationRegistry.getInstrumentation().targetContext
                .getString(R.string.error_failed_load_media_types_data)
        )
        composeRule.onNodeWithText(NO_MEDIA_TYPES).assertDoesNotExist()
    }

    @Test
    fun loadedTypes_comeWithoutTheEmptyText() {
        showScreen()
        composeRule.awaitText("Water")

        composeRule.onNodeWithText(NO_MEDIA_TYPES).assertDoesNotExist()
    }

    @Test
    fun loadError_staysWithRetryUntilALoadSucceeds() {
        val message = InstrumentationRegistry.getInstrumentation().targetContext
            .getString(R.string.error_failed_load_media_types_data)
        media.typesFailure = true
        showScreen()
        composeRule.awaitLoadError(message)
        composeRule.onNodeWithText(NO_MEDIA_TYPES).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(ADD).assertIsDisplayed()

        val gate = CompletableDeferred<Unit>().also { media.typesGate = it }
        media.typesFailure = false
        composeRule.retry { media.typeLoads }
        composeRule.assertNoLoadError(message)

        gate.complete(Unit)
        composeRule.awaitText("Water")
        composeRule.assertNoLoadError(message)
    }

    private fun showScreen() {
        val viewModel = MediaViewModel(MediaRepository(media))
        composeRule.setContent { MaterialTheme { MediaScreen(viewModel = viewModel, onOpenDetails = {}) } }
        composeRule.waitUntil(WAIT) { media.typeLoads > 0 }
        composeRule.waitForIdle()
    }
}

/** The meter readings of one media type, on a fake API helper. */
@RunWith(AndroidJUnit4::class)
class MediaDetailsScreenLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val media = FakeMedia()
    private val today = LocalDate.now()

    @Test
    fun cards_showMonthUsageAndReading() {
        openScreen()

        val expected = listOf(
            "Grudzień 2026", usage("20.5"), reading("130.5"),
            "Listopad 2026", usage("10"), reading("110"),
            "Styczeń 2026", usage("100"), reading("100")
        )
        val tops = expected.map {
            composeRule.onNodeWithText(it, useUnmergedTree = true).assertIsDisplayed()
                .fetchSemanticsNode().boundsInRoot.top
        }
        // Each card is below the previous one.
        (0..1).forEach { card ->
            val lowest = tops.subList(card * 3, card * 3 + 3).maxOf { it }
            val next = tops.subList(card * 3 + 3, card * 3 + 6).minOf { it }
            assertTrue("$expected at $tops", lowest < next)
        }
        composeRule.onNodeWithText("Water").assertDoesNotExist()
        composeRule.onNodeWithText("12-2026").assertDoesNotExist()
    }

    @Test
    fun swipe_removesThatReading() {
        openScreen()

        composeRule.onNodeWithText("Listopad 2026").performTouchInput { swipeLeft() }

        composeRule.waitUntil(WAIT) { media.removed.isNotEmpty() }
        composeRule.waitForIdle()
        assertEquals(listOf(2), media.removed.toList())
        composeRule.onNodeWithText("Listopad 2026").assertDoesNotExist()
    }

    @Test
    fun addDialog_startsWithTodayAndNoValue() {
        openDialog()

        composeRule.dateField().assert(hasText(polishDate(today)))
        composeRule.onNodeWithText("Zmień datę").assertDoesNotExist()
        composeRule.assertNoDatePicker()
        assertEquals("", valueField().fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
    }

    @Test
    fun emptyValue_isRejected() {
        openDialog()

        confirm()

        composeRule.waitUntil(WAIT) {
            composeRule.onAllNodesWithText("nie jest liczbą", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(emptyList<MediaRegisterRequest>(), media.added.toList())
    }

    @Test
    fun reading_isSentWithTheMonthOfTheChosenDate() {
        openDialog()
        val date = today.minusDays(40)
        composeRule.pickDate(date, "OK")
        composeRule.dateField().assert(hasText(polishDate(date)))
        valueField().performTextReplacement("140,5")

        confirm()

        composeRule.waitUntil(WAIT) { media.added.isNotEmpty() }
        assertEquals(
            listOf(MediaRegisterRequest(3, BigDecimal("140.5"), date.year, date.monthValue)),
            media.added.toList()
        )
    }

    @Test
    fun addDialog_isConfirmedWithDodaj() {
        openDialog()

        composeRule.onNode(hasText("OK") and hasAnyAncestor(isDialog())).assertDoesNotExist()
        composeRule.onNode(hasText("Anuluj") and hasAnyAncestor(isDialog())).assertIsDisplayed()
        composeRule.onNode(confirmButton()).assertHasClickAction()
    }

    @Test
    fun noReadings_isSaidOnlyOnceTheyAreLoaded() {
        val gate = CompletableDeferred<Unit>().also { media.usagesGate = it }
        media.usages = emptyList()
        showScreen()
        composeRule.onNodeWithText(NO_READINGS).assertDoesNotExist()

        gate.complete(Unit)

        composeRule.awaitText(NO_READINGS)
    }

    @Test
    fun failedLoad_doesNotSayThereAreNoReadings() {
        media.usagesFailure = true
        showScreen()

        composeRule.awaitText("Load failed")
        composeRule.onNodeWithText(NO_READINGS).assertDoesNotExist()
    }

    @Test
    fun loadedReadings_comeWithoutTheEmptyText() {
        openScreen()

        composeRule.onNodeWithText(NO_READINGS).assertDoesNotExist()
    }

    @Test
    fun removingTheLastReading_saysThereAreNone() {
        media.usages = listOf(MediaUsage(3, 2026, 12, BigDecimal("130.5")))
        openScreen()

        composeRule.onNodeWithText("Grudzień 2026").performTouchInput { swipeLeft() }

        composeRule.waitUntil(WAIT) { media.removed.isNotEmpty() }
        composeRule.awaitText(NO_READINGS)
        composeRule.onNodeWithText("Grudzień 2026").assertDoesNotExist()
    }

    @Test
    fun failedRemovalOfTheLastReading_bringsItBackWithoutTheEmptyText() {
        media.usages = listOf(MediaUsage(3, 2026, 12, BigDecimal("130.5")))
        media.removeFailure = true
        openScreen()

        composeRule.onNodeWithText("Grudzień 2026").performTouchInput { swipeLeft() }

        composeRule.awaitText("Remove failed")
        composeRule.awaitText("Grudzień 2026")
        composeRule.onNodeWithText(NO_READINGS).assertDoesNotExist()
    }

    @Test
    fun loadError_staysWithRetryUntilALoadSucceeds() {
        media.usagesFailure = true
        showScreen()
        composeRule.awaitLoadError("Load failed")
        composeRule.onNodeWithText(NO_READINGS).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(ADD).assertIsDisplayed()

        val gate = CompletableDeferred<Unit>().also { media.usagesGate = it }
        media.usagesFailure = false
        composeRule.retry { media.usageLoads }
        composeRule.assertNoLoadError("Load failed")

        gate.complete(Unit)
        composeRule.awaitText("Grudzień 2026")
        composeRule.assertNoLoadError("Load failed")
    }

    private fun usage(value: String) = "Zużycie: ${formatQuantity(BigDecimal(value))}"

    private fun reading(value: String) = "Odczyt: ${formatQuantity(BigDecimal(value))}"

    private fun valueField() =
        composeRule.onNode(hasSetTextAction() and hasText("Odczyt") and hasAnyAncestor(isDialog()))

    private fun confirmButton() = hasText(ADD) and hasClickAction() and hasAnyAncestor(isDialog())

    private fun confirm() {
        composeRule.onNode(confirmButton()).performClick()
        composeRule.waitForIdle()
    }

    private fun openDialog() {
        openScreen()
        composeRule.onNodeWithContentDescription(ADD).performClick()
        composeRule.waitForIdle()
    }

    private fun openScreen() {
        showScreen()
        composeRule.awaitText("Grudzień 2026")
        composeRule.waitForIdle()
    }

    private fun showScreen() {
        val viewModel = MediaViewModel(MediaRepository(media))
        composeRule.setContent {
            MaterialTheme {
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
        composeRule.waitUntil(WAIT) { media.usageLoads > 0 }
        composeRule.waitForIdle()
    }
}

private class FakeCategories : CategoryApiHelper {
    @Volatile var loads = 0
    @Volatile var failure = false

    /** Holds the loads of categories until completed. */
    @Volatile var gate: CompletableDeferred<Unit>? = null
    @Volatile var items = listOf(Category(4, "Food", BigDecimal("12.50"), BigDecimal("300.00")))

    override suspend fun getCategories(): Response<List<Category>> {
        loads += 1
        gate?.await()
        return if (failure) loadError() else Response.success(items)
    }

    @Volatile var allLoads = 0

    override suspend fun getAllCategories(): Response<List<CategoryName>> {
        allLoads += 1
        return Response.success(items.map { CategoryName(it.id, it.name) })
    }

    @Volatile var detailLoads = 0
    @Volatile var changeFailure = false

    /** Holds a category change until completed. */
    @Volatile var changeGate: CompletableDeferred<Unit>? = null
    val changes = CopyOnWriteArrayList<AssortmentCategoryRequest>()
    private val moved = CopyOnWriteArrayList<Long>()

    @Volatile var detailsFailure = false

    /** Holds the loads of details until completed. */
    @Volatile var detailsGate: CompletableDeferred<Unit>? = null
    @Volatile var details = listOf(
        CategoryDetails(1, "Bread", BigDecimal("4.20")),
        CategoryDetails(2, "Milk", BigDecimal("3.10"))
    )

    override suspend fun getCategoryDetails(categoryId: Int): Response<List<CategoryDetails>> {
        detailLoads += 1
        detailsGate?.await()
        if (detailsFailure) return loadError()
        return Response.success(details.filterNot { it.assortmentId in moved })
    }

    override suspend fun changeCategory(request: AssortmentCategoryRequest): Response<Assortment> {
        changes += request
        changeGate?.await()
        if (changeFailure) return loadError()
        moved += request.id
        return Response.success(Assortment(request.id, "Milk", request.categoryId))
    }
}

private class FakeMedia : MediaApiHelper {
    val added = CopyOnWriteArrayList<MediaRegisterRequest>()
    val addedTypes = CopyOnWriteArrayList<MediaTypeRequest>()
    val removed = CopyOnWriteArrayList<Int>()

    @Volatile var typeLoads = 0
    @Volatile var typesFailure = false

    /** Holds the loads of types until completed. */
    @Volatile var typesGate: CompletableDeferred<Unit>? = null
    @Volatile var types = listOf(MediaType(3, "Water"))

    @Volatile var usageLoads = 0
    @Volatile var usagesFailure = false
    @Volatile var removeFailure = false

    /** Holds the loads of readings until completed. */
    @Volatile var usagesGate: CompletableDeferred<Unit>? = null

    /** Newest first, as the server sends them. */
    @Volatile var usages = listOf(
        MediaUsage(3, 2026, 12, BigDecimal("130.5")),
        MediaUsage(2, 2026, 11, BigDecimal("110.0")),
        MediaUsage(1, 2026, 1, BigDecimal("100.0"))
    )

    override suspend fun getMediaTypes(): Response<List<MediaType>> {
        typeLoads += 1
        typesGate?.await()
        return if (typesFailure) loadError() else Response.success(types)
    }

    override suspend fun addNewMediaType(mediaTypeRequest: MediaTypeRequest): Response<MediaType> {
        addedTypes += mediaTypeRequest
        return Response.success(MediaType(4, mediaTypeRequest.mediaName))
    }

    override suspend fun getMediaUsageByType(mediaTypeId: Int): Response<List<MediaUsage>> {
        usageLoads += 1
        usagesGate?.await()
        return if (usagesFailure) loadError() else Response.success(usages)
    }

    override suspend fun addMediaUsageEntry(mediaUsageRequest: MediaRegisterRequest): Response<List<MediaUsage>> {
        added += mediaUsageRequest
        return Response.success(usages)
    }

    override suspend fun removeMediaUsageItem(id: Int): Response<Void> {
        removed += id
        return if (removeFailure) loadError() else Response.success(null)
    }
}
