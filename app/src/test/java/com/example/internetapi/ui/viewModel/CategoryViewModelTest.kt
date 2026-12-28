package com.example.internetapi.ui.viewModel

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import com.example.internetapi.api.CategoryApiHelper
import com.example.internetapi.api.Resource
import com.example.internetapi.models.Assortment
import com.example.internetapi.models.AssortmentCategoryRequest
import com.example.internetapi.models.CategoryName
import com.example.internetapi.models.Category
import com.example.internetapi.models.CategoryDetails
import com.example.internetapi.models.Status
import com.example.internetapi.repository.CategoryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.newSingleThreadContext
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.ResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import retrofit2.Response
import java.math.BigDecimal
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalCoroutinesApi::class)
class CategoryViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val mainThread = newSingleThreadContext("CategoryViewModelTestMain")

    @Before
    fun setUp() {
        Dispatchers.setMain(mainThread)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        mainThread.close()
    }

    @Test
    fun getCategories_emitsSuccessWithReturnedList() {
        val expected = listOf(
            Category(1, "Food", BigDecimal("120.00"), BigDecimal("450.00")),
            Category(2, "Transport", BigDecimal("60.00"), BigDecimal("200.00"))
        )
        val viewModel = createViewModel(
            helper = FakeCategoryApiHelper(getCategoriesResponse = Response.success(expected))
        )

        val values = viewModel.getCategories().awaitUntilStatus(Status.SUCCESS)

        assertEquals(Status.SUCCESS, values.last().status)
        assertEquals(expected, values.last().data)
    }

    @Test
    fun getCategories_emitsErrorWhenApiFails() {
        val viewModel = createViewModel(
            helper = FakeCategoryApiHelper(getCategoriesResponse = errorResponse())
        )

        val values = viewModel.getCategories().awaitUntilStatus(Status.ERROR)

        assertEquals(Status.ERROR, values.last().status)
    }

    @Test
    fun getCategoryDetails_emitsSuccessWithReturnedDetails() {
        val expected = listOf(
            CategoryDetails(assortmentId = 10, name = "Milk", price = BigDecimal("8.50")),
            CategoryDetails(assortmentId = 11, name = "Bread", price = BigDecimal("4.20"))
        )
        val viewModel = createViewModel(
            helper = FakeCategoryApiHelper(getCategoryDetailsResponse = Response.success(expected))
        )

        val values = viewModel.getCategoryDetails(1).awaitUntilStatus(Status.SUCCESS)

        assertEquals(Status.SUCCESS, values.last().status)
        assertEquals(expected, values.last().data)
    }

    @Test
    fun getCategoryDetails_emitsErrorWhenApiFails() {
        val viewModel = createViewModel(
            helper = FakeCategoryApiHelper(getCategoryDetailsResponse = errorResponse())
        )

        val values = viewModel.getCategoryDetails(1).awaitUntilStatus(Status.ERROR)

        assertEquals(Status.ERROR, values.last().status)
    }

    @Test
    fun getAllCategories_emitsSuccessInServerOrder() {
        val expected = listOf(CategoryName(5, "Transport"), CategoryName(6, "Chemia"))
        val viewModel = createViewModel(FakeCategoryApiHelper(getAllCategoriesResponse = Response.success(expected)))

        val values = viewModel.getAllCategories().awaitUntilStatus(Status.SUCCESS)

        assertEquals(expected, values.last().data)
    }

    @Test
    fun getAllCategories_emitsErrorWhenApiFails() {
        val viewModel = createViewModel(FakeCategoryApiHelper(getAllCategoriesResponse = errorResponse()))

        val values = viewModel.getAllCategories().awaitUntilStatus(Status.ERROR)

        assertEquals(Status.ERROR, values.last().status)
    }

    @Test
    fun changeCategory_sendsTheItemAndTheNewCategory() {
        val expected = Assortment(id = 10, name = "Milk", categoryId = 5)
        val helper = FakeCategoryApiHelper(changeCategoryResponse = Response.success(expected))

        val values = createViewModel(helper).changeCategory(10L, 5).awaitUntilStatus(Status.SUCCESS)

        assertEquals(listOf(AssortmentCategoryRequest(id = 10L, categoryId = 5L)), helper.changes)
        assertEquals(expected, values.last().data)
    }

    @Test
    fun changeCategory_emitsErrorWhenApiFails() {
        val helper = FakeCategoryApiHelper(changeCategoryResponse = errorResponse())

        val values = createViewModel(helper).changeCategory(10L, 5).awaitUntilStatus(Status.ERROR)

        assertEquals(Status.ERROR, values.last().status)
        assertEquals(1, helper.changes.size)
    }

    private fun createViewModel(helper: CategoryApiHelper): CategoryViewModel {
        return CategoryViewModel(CategoryRepository(helper))
    }

    private fun <T> LiveData<Resource<T>>.awaitUntilStatus(target: Status): List<Resource<T>> {
        val values = mutableListOf<Resource<T>>()
        val latch = CountDownLatch(1)
        val observer = object : Observer<Resource<T>> {
            override fun onChanged(value: Resource<T>?) {
                if (value != null) {
                    values += value
                    if (value.status == target) {
                        latch.countDown()
                        removeObserver(this)
                    }
                }
            }
        }

        observeForever(observer)
        val completed = latch.await(2, TimeUnit.SECONDS)
        kotlin.runCatching { removeObserver(observer) }
        assertTrue("Timed out waiting for LiveData emission", completed)
        return values
    }

    private fun <T> errorResponse(): Response<T> {
        return Response.error(500, ResponseBody.create(null, "{\"error\":\"test\"}"))
    }
}

private class FakeCategoryApiHelper(
    private val getCategoriesResponse: Response<List<Category>> = Response.success(emptyList()),
    private val getCategoryDetailsResponse: Response<List<CategoryDetails>> = Response.success(emptyList()),
    private val changeCategoryResponse: Response<Assortment> = Response.success(Assortment(1, "Item", 1)),
    private val getAllCategoriesResponse: Response<List<CategoryName>> = Response.success(emptyList())
) : CategoryApiHelper {

    override suspend fun getAllCategories(): Response<List<CategoryName>> = getAllCategoriesResponse

    val changes = CopyOnWriteArrayList<AssortmentCategoryRequest>()

    override suspend fun changeCategory(request: AssortmentCategoryRequest): Response<Assortment> {
        changes += request
        return changeCategoryResponse
    }

    override suspend fun getCategories(): Response<List<Category>> = getCategoriesResponse

    override suspend fun getCategoryDetails(categoryId: Int): Response<List<CategoryDetails>> = getCategoryDetailsResponse
}
