package com.example.internetapi.api

import com.example.internetapi.global.MonthSelector
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.math.BigDecimal

/** The account operations request and its JSON, with canned responses; no network is used. */
class AccountOperationsApiTest {

    private lateinit var sentRequest: Request

    @After
    fun resetMonth() {
        MonthSelector.month = 0
    }

    @Test
    fun getAccountOperations_sendsTheSelectedMonth() = runBlocking {
        MonthSelector.month = -2

        helper("[]").getAccountOperations(2)

        assertEquals("GET", sentRequest.method)
        assertEquals("/api/account/2/operations", sentRequest.url.encodedPath)
        assertEquals("-2", sentRequest.url.queryParameter("month"))
    }

    @Test
    fun getAccountOperations_readsTheMonthOnEveryRequest() = runBlocking {
        val helper = helper("[]")
        MonthSelector.month = -1
        helper.getAccountOperations(2)
        MonthSelector.month = 0

        helper.getAccountOperations(2)

        assertEquals("0", sentRequest.url.queryParameter("month"))
    }

    @Test
    fun getAccountOperations_readsTheName() = runBlocking {
        val operation = helper(
            """[{"id":31,"date":"2026-12-28","value":12.00,"account":2,"type":"OUTCOME","name":"Biedronka"}]"""
        ).getAccountOperations(2).body()!!.single()

        assertEquals("Biedronka", operation.name)
        assertEquals(31L, operation.id)
        assertEquals(BigDecimal("12.00"), operation.value)
    }

    @Test
    fun getAccountOperations_readsAnAnswerWithoutNames() = runBlocking {
        val operations = helper(
            """[{"id":31,"date":"2026-12-28","value":12.00,"account":2,"type":"OUTCOME"},
                {"id":32,"date":"2026-12-28","value":5.00,"account":2,"type":"INCOME","name":null}]"""
        ).getAccountOperations(2).body()!!

        assertEquals(2, operations.size)
        operations.forEach { assertNull(it.name) }
    }

    private fun helper(responseJson: String): AccountApiHelper {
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
            .create(AccountApiService::class.java)
        return AccountApiHelperImpl(service)
    }
}
