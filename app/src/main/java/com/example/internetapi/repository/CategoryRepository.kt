package com.example.internetapi.repository

import com.example.internetapi.api.CategoryApiHelper
import com.example.internetapi.models.AssortmentCategoryRequest
import com.example.internetapi.models.CategoryName
import retrofit2.Response
import javax.inject.Inject

class CategoryRepository @Inject constructor(
    private val apiHelper: CategoryApiHelper
) {
    suspend fun getCategories() = apiHelper.getCategories()
    suspend fun getCategoryDetails(categoryId: Int) = apiHelper.getCategoryDetails(categoryId)
    /** A server without the full list offers the categories with spending this year. */
    suspend fun getAllCategories(): Response<List<CategoryName>> {
        val response = apiHelper.getAllCategories()
        if (response.code() != 404) return response
        val used = apiHelper.getCategories()
        val body = used.body()
        return if (used.isSuccessful && body != null) {
            Response.success(body.map { CategoryName(it.id, it.name) })
        } else {
            Response.error(used.code(), used.errorBody() ?: response.errorBody()!!)
        }
    }

    suspend fun changeCategory(request: AssortmentCategoryRequest) = apiHelper.changeCategory(request)
}
