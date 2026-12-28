package com.example.internetapi.api

import com.example.internetapi.global.MonthSelector
import com.example.internetapi.models.*
import retrofit2.Response
import retrofit2.http.*
import javax.inject.Inject

interface CategoryApiService {

    @GET("category")
    suspend fun getCategories(@Query("month") month: Int): Response<List<Category>>

    @GET("category/{categoryId}/details")
    suspend fun getCategoryDetails(@Path("categoryId") categoryId: Int, @Query("month") month: Int): Response<List<CategoryDetails>>

    @GET("category/all")
    suspend fun getAllCategories(): Response<List<CategoryName>>

    @POST("assortment/change-category")
    suspend fun changeCategory(@Body request: AssortmentCategoryRequest): Response<Assortment>
}

class CategoryApiHelperImpl @Inject constructor(private val apiService: CategoryApiService) :
    CategoryApiHelper {

    override suspend fun getCategories(): Response<List<Category>> {
        return apiService.getCategories(MonthSelector.month)
    }

    override suspend fun getCategoryDetails(categoryId: Int): Response<List<CategoryDetails>> {
        return apiService.getCategoryDetails(categoryId, MonthSelector.month)
    }

    override suspend fun getAllCategories(): Response<List<CategoryName>> {
        return apiService.getAllCategories()
    }

    override suspend fun changeCategory(request: AssortmentCategoryRequest): Response<Assortment> {
        return apiService.changeCategory(request)
    }
}

interface CategoryApiHelper {

    suspend fun getAllCategories(): Response<List<CategoryName>>
    suspend fun getCategories(): Response<List<Category>>
    suspend fun getCategoryDetails(categoryId: Int): Response<List<CategoryDetails>>
    suspend fun changeCategory(request: AssortmentCategoryRequest): Response<Assortment>
}
