package com.example.internetapi.api

import com.example.internetapi.models.BondDetails
import com.example.internetapi.models.BondPeriod
import com.example.internetapi.models.BondType
import com.example.internetapi.models.CreateBondRequest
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
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.math.BigDecimal

/** Checks paths, methods and JSON with canned responses; no network is used. */
class BondApiServiceTest {

    private lateinit var sentRequest: Request

    @Test
    fun getBonds_readsAllFieldsAndNullsInApiOrder() = runBlocking {
        val bonds = helper("[$TOS_JSON,$COI_JSON]").getBonds().body()

        assertRequest("GET", "/api/bonds")
        assertEquals(listOf(tosBond, coiBond), bonds)
    }

    @Test
    fun createBond_leavesOutNullFieldsAndReadsCreatedBond() = runBlocking {
        val bond = helper(TOS_JSON).createBond(
            CreateBondRequest(
                accountId = 1,
                type = BondType.TOS,
                quantity = 3,
                firstPeriodRate = BigDecimal("4.40"),
                earlyRedemptionFee = BigDecimal("1.00"),
                purchaseDate = "2026-12-10"
            )
        ).body()

        assertRequest("POST", "/api/bonds")
        assertBody(
            """{"accountId":1,"type":"TOS","quantity":3,"firstPeriodRate":4.40,"earlyRedemptionFee":1.00,
               "purchaseDate":"2026-12-10"}"""
        )
        assertEquals(tosBond, bond)
    }

    @Test
    fun createBond_sendsPriceMarginAndDisabledDeduction() = runBlocking {
        helper(COI_JSON).createBond(
            CreateBondRequest(
                accountId = 1,
                type = BondType.COI,
                quantity = 50,
                purchasePrice = BigDecimal("99.90"),
                firstPeriodRate = BigDecimal("4.75"),
                margin = BigDecimal("1.50"),
                earlyRedemptionFee = BigDecimal("2.00"),
                deductFromAccount = false
            )
        )

        assertBody(
            """{"accountId":1,"type":"COI","quantity":50,"purchasePrice":99.90,"firstPeriodRate":4.75,"margin":1.50,
               "earlyRedemptionFee":2.00,"deductFromAccount":false}"""
        )
    }

    private fun assertRequest(method: String, path: String) {
        assertEquals(method, sentRequest.method)
        assertEquals(path, sentRequest.url.encodedPath)
    }

    private fun assertBody(expectedJson: String) {
        val buffer = Buffer().also { sentRequest.body!!.writeTo(it) }
        assertEquals(JsonParser().parse(expectedJson), JsonParser().parse(buffer.readUtf8()))
    }

    private fun helper(responseJson: String): BondApiHelper {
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
            .create(BondApiService::class.java)
        return BondApiHelperImpl(service)
    }

    private companion object {
        const val TOS_JSON = """{"id":1,"accountId":1,"type":"TOS","series":"TOS1229","quantity":3,
            "purchasePrice":100.00,"nominalValue":300.00,"purchaseDate":"2026-12-10","maturityDate":"2029-12-10",
            "recordedDate":"2026-12-26","margin":null,"earlyRedemptionFee":1.00,"periods":[
            {"number":1,"startDate":"2026-12-10","endDate":"2027-12-10","annualRate":4.40},
            {"number":2,"startDate":"2027-12-10","endDate":"2028-12-10","annualRate":4.40},
            {"number":3,"startDate":"2028-12-10","endDate":"2029-12-10","annualRate":4.40}]}"""
        const val COI_JSON = """{"id":2,"accountId":1,"type":"COI","series":"COI1230","quantity":50,
            "purchasePrice":99.90,"nominalValue":5000.00,"purchaseDate":"2026-12-26","maturityDate":"2030-12-26",
            "recordedDate":"2026-12-26","margin":1.50,"earlyRedemptionFee":2.00,"periods":[
            {"number":1,"startDate":"2026-12-26","endDate":"2027-12-26","annualRate":4.75},
            {"number":2,"startDate":"2027-12-26","endDate":"2028-12-26","annualRate":null},
            {"number":3,"startDate":"2028-12-26","endDate":"2029-12-26","annualRate":null},
            {"number":4,"startDate":"2029-12-26","endDate":"2030-12-26","annualRate":null}]}"""

        val tosBond = BondDetails(
            id = 1,
            accountId = 1,
            type = "TOS",
            series = "TOS1229",
            quantity = 3,
            nominalValue = BigDecimal("300.00"),
            purchasePrice = BigDecimal("100.00"),
            purchaseDate = "2026-12-10",
            maturityDate = "2029-12-10",
            recordedDate = "2026-12-26",
            margin = null,
            earlyRedemptionFee = BigDecimal("1.00"),
            periods = listOf(
                BondPeriod(1, "2026-12-10", "2027-12-10", BigDecimal("4.40")),
                BondPeriod(2, "2027-12-10", "2028-12-10", BigDecimal("4.40")),
                BondPeriod(3, "2028-12-10", "2029-12-10", BigDecimal("4.40"))
            )
        )
        val coiBond = BondDetails(
            id = 2,
            accountId = 1,
            type = "COI",
            series = "COI1230",
            quantity = 50,
            nominalValue = BigDecimal("5000.00"),
            purchasePrice = BigDecimal("99.90"),
            purchaseDate = "2026-12-26",
            maturityDate = "2030-12-26",
            recordedDate = "2026-12-26",
            margin = BigDecimal("1.50"),
            earlyRedemptionFee = BigDecimal("2.00"),
            periods = listOf(
                BondPeriod(1, "2026-12-26", "2027-12-26", BigDecimal("4.75")),
                BondPeriod(2, "2027-12-26", "2028-12-26", null),
                BondPeriod(3, "2028-12-26", "2029-12-26", null),
                BondPeriod(4, "2029-12-26", "2030-12-26", null)
            )
        )
    }
}
