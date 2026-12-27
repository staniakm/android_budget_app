package com.example.internetapi.api

import com.example.internetapi.models.CloseDepositRequest
import com.example.internetapi.models.CreateDepositRequest
import com.example.internetapi.models.UpdateDepositRequest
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
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.math.BigDecimal

/** Checks paths, methods and JSON with canned responses; no network is used. */
class DepositApiServiceTest {

    private lateinit var sentRequest: Request

    @Test
    fun getDeposits_readsAllFields() = runBlocking {
        val deposit = helper("[$DEPOSIT_JSON]").getDeposits().body()!!.single()

        assertRequest("GET", "/api/deposits")
        assertEquals(5L, deposit.id)
        assertEquals("Lokata", deposit.name)
        assertEquals(2, deposit.accountId)
        assertEquals(BigDecimal("10000.00"), deposit.amount)
        assertEquals(BigDecimal("5.2500"), deposit.annualRate)
        assertEquals("2026-12-01", deposit.startDate)
        assertEquals("2027-03-01", deposit.endDate)
        assertTrue(deposit.autoRenew)
        assertEquals(BigDecimal("50.00"), deposit.earlyCloseInterestPercent)
        assertEquals(BigDecimal("129.45"), deposit.atMaturity.grossInterest)
        assertEquals(BigDecimal("24.60"), deposit.atMaturity.tax)
        assertEquals(BigDecimal("104.85"), deposit.atMaturity.netInterest)
        assertEquals(BigDecimal("10104.85"), deposit.atMaturity.payout)
        assertEquals(BigDecimal("35.96"), deposit.accruedInterest)
        assertEquals(BigDecimal("10014.56"), deposit.ifClosedToday.payout)
        assertEquals(BigDecimal("90.29"), deposit.lostNetInterest)
    }

    @Test
    fun getClosedDeposits_readsActualInterestAndTax() = runBlocking {
        val deposit = helper("[$CLOSED_JSON]").getClosedDeposits().body()!!.single()

        assertRequest("GET", "/api/deposits/closed")
        assertEquals("2026-12-26", deposit.closedDate)
        assertEquals(BigDecimal("20.00"), deposit.grossInterest)
        assertEquals(BigDecimal("3.80"), deposit.tax)
        assertEquals(BigDecimal("16.20"), deposit.netInterest)
        assertEquals(BigDecimal("10016.20"), deposit.payout)
    }

    @Test
    fun getClosedDeposits_readsSuccessorOfEachDeposit() = runBlocking {
        val deposits = helper("[$RENEWED_JSON,$CLOSED_JSON]").getClosedDeposits().body()!!

        assertEquals(listOf(6L, null), deposits.map { it.renewedDepositId })
    }

    @Test
    fun createDeposit_leavesOutMissingStartDate() = runBlocking {
        helper(DEPOSIT_JSON).createDeposit(
            CreateDepositRequest(
                name = "Lokata",
                accountId = 2,
                amount = BigDecimal("10000.00"),
                annualRate = BigDecimal("5.25"),
                endDate = "2027-03-01",
                startDate = null,
                autoRenew = true,
                earlyCloseInterestPercent = BigDecimal("50"),
                deductFromAccount = false
            ),
            KEY
        )

        assertRequest("POST", "/api/deposits")
        assertBody(
            """{"name":"Lokata","accountId":2,"amount":10000.00,"annualRate":5.25,"endDate":"2027-03-01",
               "autoRenew":true,"earlyCloseInterestPercent":50,"deductFromAccount":false}"""
        )
    }

    @Test
    fun createDeposit_sendsChosenStartDate() = runBlocking {
        helper(DEPOSIT_JSON).createDeposit(
            CreateDepositRequest(
                name = "Lokata",
                accountId = 2,
                amount = BigDecimal("10000.00"),
                annualRate = BigDecimal("5.25"),
                endDate = "2027-03-01",
                startDate = "2026-12-01"
            ),
            KEY
        )

        assertBody(
            """{"name":"Lokata","accountId":2,"amount":10000.00,"annualRate":5.25,"endDate":"2027-03-01",
               "startDate":"2026-12-01"}"""
        )
    }

    @Test
    fun updateDeposit_sendsAutoRenew() = runBlocking {
        helper(DEPOSIT_JSON).updateDeposit(5, UpdateDepositRequest(autoRenew = false))

        assertRequest("PUT", "/api/deposits/5")
        assertBody("""{"autoRenew":false}""")
    }

    @Test
    fun closeDeposit_sendsBankValues() = runBlocking {
        helper(CLOSED_JSON).closeDeposit(5, CloseDepositRequest(BigDecimal("20.00"), BigDecimal("3.80")))

        assertRequest("POST", "/api/deposits/5/close")
        assertBody("""{"grossInterest":20.00,"tax":3.80}""")
    }

    @Test
    fun closeDeposit_withoutBankValuesSendsEmptyObject() = runBlocking {
        helper(CLOSED_JSON).closeDeposit(5, CloseDepositRequest())

        assertBody("{}")
    }

    @Test
    fun closeDeposit_readsNullSuccessor() = runBlocking {
        val deposit = helper(CLOSED_JSON).closeDeposit(5, CloseDepositRequest()).body()!!

        assertNull(deposit.renewedDepositId)
    }

    @Test
    fun closeDeposit_readsSuccessorId() = runBlocking {
        val deposit = helper(RENEWED_JSON).closeDeposit(5, CloseDepositRequest()).body()!!

        assertEquals(6L, deposit.renewedDepositId)
    }

    @Test
    fun createDeposit_sendsRequestKeyHeader() = runBlocking {
        helper(DEPOSIT_JSON).createDeposit(keyRequest, KEY)

        assertRequest("POST", "/api/deposits")
        assertEquals(listOf(KEY), sentRequest.headers("Idempotency-Key"))
        assertBody(
            """{"name":"Lokata","accountId":2,"amount":10000.00,"annualRate":5.25,"endDate":"2027-03-01"}"""
        )
    }

    @Test
    fun createDeposit_leavesOutHeaderWithoutKey() = runBlocking {
        service(DEPOSIT_JSON).createDeposit(keyRequest, null)

        assertRequest("POST", "/api/deposits")
        assertNull(sentRequest.header("Idempotency-Key"))
    }

    private val keyRequest = CreateDepositRequest(
        name = "Lokata",
        accountId = 2,
        amount = BigDecimal("10000.00"),
        annualRate = BigDecimal("5.25"),
        endDate = "2027-03-01"
    )

    private fun assertRequest(method: String, path: String) {
        assertEquals(method, sentRequest.method)
        assertEquals(path, sentRequest.url.encodedPath)
    }

    private fun assertBody(expectedJson: String) {
        val buffer = Buffer().also { sentRequest.body!!.writeTo(it) }
        assertEquals(JsonParser().parse(expectedJson), JsonParser().parse(buffer.readUtf8()))
    }

    private fun helper(responseJson: String): DepositApiHelper = DepositApiHelperImpl(service(responseJson))

    private fun service(responseJson: String): DepositApiService {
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
        return Retrofit.Builder()
            .baseUrl("http://localhost/api/")
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(DepositApiService::class.java)
    }

    private companion object {
        const val KEY = "deposit-request-key-0001"
        const val DEPOSIT_JSON = """{"id":5,"name":"Lokata","accountId":2,"amount":10000.00,"annualRate":5.2500,
            "startDate":"2026-12-01","endDate":"2027-03-01","autoRenew":true,"earlyCloseInterestPercent":50.00,
            "atMaturity":{"grossInterest":129.45,"tax":24.60,"netInterest":104.85,"payout":10104.85},
            "accruedInterest":35.96,
            "ifClosedToday":{"grossInterest":17.98,"tax":3.42,"netInterest":14.56,"payout":10014.56},
            "lostNetInterest":90.29}"""
        const val CLOSED_FIELDS = """"id":5,"name":"Lokata","accountId":2,"amount":10000.00,"annualRate":5.2500,
            "startDate":"2026-12-01","endDate":"2027-03-01","closedDate":"2026-12-26",
            "grossInterest":20.00,"tax":3.80,"netInterest":16.20,"payout":10016.20"""
        const val CLOSED_JSON = """{$CLOSED_FIELDS,"renewedDepositId":null}"""
        const val RENEWED_JSON = """{$CLOSED_FIELDS,"renewedDepositId":6}"""
    }
}
