package com.example.internetapi.api

import com.example.internetapi.models.Assortment
import com.example.internetapi.models.AssortmentCategoryRequest
import com.example.internetapi.models.CategoryName
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/** The category change request and its JSON, with a canned response; no network is used. */
class CategoryChangeApiTest {

    private lateinit var sentRequest: Request

    @Test
    fun changeCategory_postsBothIds() = runBlocking {
        helper().changeCategory(AssortmentCategoryRequest(id = 10L, categoryId = 5L))

        assertEquals("POST", sentRequest.method)
        assertEquals("/api/assortment/change-category", sentRequest.url.encodedPath)
        val sent = Buffer().also { sentRequest.body!!.writeTo(it) }.readUtf8()
        assertEquals(JsonParser().parse("""{"id":10,"categoryId":5}"""), JsonParser().parse(sent))
    }

    @Test
    fun changeCategory_readsTheChangedItem() = runBlocking {
        val changed = helper().changeCategory(AssortmentCategoryRequest(id = 10L, categoryId = 5L)).body()

        assertEquals(Assortment(id = 10L, name = "Milk", categoryId = 5L), changed)
    }

    @Test
    fun getAllCategories_asksForEveryCategoryWithoutAMonth() = runBlocking {
        val categories = helper("""[{"id":5,"name":"Transport"},{"id":6,"name":"Chemia"}]""")
            .getAllCategories().body()

        assertEquals("GET", sentRequest.method)
        assertEquals("/api/category/all", sentRequest.url.encodedPath)
        assertNull(sentRequest.url.query)
        assertEquals(listOf(CategoryName(5, "Transport"), CategoryName(6, "Chemia")), categories)
    }

    private fun helper(responseJson: String = """{"id":10,"name":"Milk","categoryId":5}"""): CategoryApiHelper {
        val client = OkHttpClient.Builder().addInterceptor(object : Interceptor {
            override fun intercept(chain: Interceptor.Chain): Response {
                sentRequest = chain.request()
                return Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(responseJson.toResponseBody("application/json".toMediaType()))
                    .build()
            }
        }).build()
        val service = Retrofit.Builder()
            .baseUrl("http://localhost/api/")
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(CategoryApiService::class.java)
        return CategoryApiHelperImpl(service)
    }
}
