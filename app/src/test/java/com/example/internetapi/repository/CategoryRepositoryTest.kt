package com.example.internetapi.repository

import com.example.internetapi.api.CategoryApiHelper
import com.example.internetapi.models.Assortment
import com.example.internetapi.models.AssortmentCategoryRequest
import com.example.internetapi.models.Category
import com.example.internetapi.models.CategoryDetails
import com.example.internetapi.models.CategoryName
import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.Response
import java.math.BigDecimal

/** The full category list, with the fallback for a server which does not have it yet. */
class CategoryRepositoryTest {

    private val monthly = listOf(
        Category(5, "Transport", BigDecimal("1.00"), BigDecimal("2.00")),
        Category(6, "Chemia", BigDecimal("3.00"), BigDecimal("4.00"))
    )

    @Test
    fun getAllCategories_returnsTheFullListWithoutAFallback() = runBlocking {
        val all = listOf(CategoryName(7, "Dom"))
        val helper = Helper(all = Response.success(all), monthly = Response.success(monthly))

        val response = CategoryRepository(helper).getAllCategories()

        assertEquals(all, response.body())
        assertEquals(0, helper.monthlyCalls)
    }

    @Test
    fun getAllCategories_onNotFoundUsesTheMonthlyList() = runBlocking {
        val helper = Helper(all = failure(404), monthly = Response.success(monthly))

        val response = CategoryRepository(helper).getAllCategories()

        assertEquals(true, response.isSuccessful)
        assertEquals(listOf(CategoryName(5, "Transport"), CategoryName(6, "Chemia")), response.body())
        assertEquals(1, helper.monthlyCalls)
    }

    @Test
    fun getAllCategories_passesTheErrorOfTheFallback() = runBlocking {
        val helper = Helper(all = failure(404), monthly = failure(503))

        val response = CategoryRepository(helper).getAllCategories()

        assertEquals(false, response.isSuccessful)
        assertEquals(503, response.code())
    }

    @Test
    fun getAllCategories_passesOtherErrorsWithoutAFallback() = runBlocking {
        listOf(400, 401, 500).forEach { code ->
            val helper = Helper(all = failure(code), monthly = Response.success(monthly))

            val response = CategoryRepository(helper).getAllCategories()

            assertEquals(code, response.code())
            assertEquals(0, helper.monthlyCalls)
        }
    }

    private fun <T> failure(code: Int): Response<T> =
        Response.error(code, ResponseBody.create(null, "{}"))

    private class Helper(
        private val all: Response<List<CategoryName>>,
        private val monthly: Response<List<Category>>
    ) : CategoryApiHelper {
        var monthlyCalls = 0

        override suspend fun getAllCategories(): Response<List<CategoryName>> = all

        override suspend fun getCategories(): Response<List<Category>> {
            monthlyCalls += 1
            return monthly
        }

        override suspend fun getCategoryDetails(categoryId: Int): Response<List<CategoryDetails>> =
            error("Not used by these tests")

        override suspend fun changeCategory(request: AssortmentCategoryRequest): Response<Assortment> =
            error("Not used by these tests")
    }
}
