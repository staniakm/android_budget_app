package com.example.internetapi.api

import com.example.internetapi.models.BondDetails
import com.example.internetapi.models.BondPeriod
import com.example.internetapi.models.BondRate
import com.example.internetapi.models.BondRedemption
import com.example.internetapi.models.BondSettlement
import com.example.internetapi.models.BondType
import com.example.internetapi.models.BondValuation
import com.example.internetapi.models.ClosedBond
import com.example.internetapi.models.CreateBondRequest
import com.example.internetapi.models.RedeemBondRequest
import com.example.internetapi.models.UpdateBondRatesRequest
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
            ),
            KEY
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
            ),
            KEY
        )

        assertBody(
            """{"accountId":1,"type":"COI","quantity":50,"purchasePrice":99.90,"firstPeriodRate":4.75,"margin":1.50,
               "earlyRedemptionFee":2.00,"deductFromAccount":false}"""
        )
    }

    @Test
    fun getBonds_readsNegativeProfitAndMissingRedemption() = runBlocking {
        val bonds = helper("[$LOSS_JSON,$MATURED_JSON]").getBonds().body()!!

        val loss = BondValuation(
            date = "2026-12-26",
            accruedInterest = BigDecimal("12.00"),
            currentValue = BigDecimal("10012.00"),
            estimated = true,
            ifRedeemedToday = BondRedemption(
                available = true,
                deduction = BigDecimal("50.00"),
                grossProfit = BigDecimal("-38.00"),
                tax = BigDecimal("0.00"),
                netProfit = BigDecimal("-38.00"),
                payout = BigDecimal("9962.00")
            )
        )
        val matured = BondValuation(
            date = "2026-12-26",
            accruedInterest = BigDecimal("13.20"),
            currentValue = BigDecimal("313.20"),
            estimated = false,
            ifRedeemedToday = null
        )
        assertEquals(listOf(loss, matured), bonds.map { it.valuation })
    }

    @Test
    fun updateRates_sendsRatesOfBondAndReadsUpdatedBond() = runBlocking {
        val bond = helper(COI_JSON).updateRates(
            7,
            UpdateBondRatesRequest(listOf(BondRate(2, BigDecimal("4.10")), BondRate(3, BigDecimal("3.7525"))))
        ).body()

        assertRequest("PUT", "/api/bonds/7/rates")
        assertBody("""{"rates":[{"number":2,"annualRate":4.10},{"number":3,"annualRate":3.7525}]}""")
        assertEquals(coiBond, bond)
    }

    @Test
    fun getBonds_readsPurchasedQuantityAndPaymentDates() = runBlocking {
        val bond = helper("[$PARTLY_REDEEMED_JSON]").getBonds().body()!!.single()

        assertEquals(60, bond.quantity)
        assertEquals(100, bond.purchasedQuantity)
        assertEquals(listOf("2026-11-16", null), bond.periods.map { it.paymentDate })
    }

    @Test
    fun getClosedBonds_readsAllFieldsAndNullsInApiOrder() = runBlocking {
        val closed = helper("[$EARLY_JSON,$AT_MATURITY_JSON]").getClosedBonds().body()

        assertRequest("GET", "/api/bonds/closed")
        assertEquals(listOf(earlyRedemption, maturityRedemption), closed)
    }

    @Test
    fun redeemBond_leavesOutMissingDateAndReadsClosedBond() = runBlocking {
        val closed = helper(EARLY_JSON).redeemBond(7, RedeemBondRequest(40, BigDecimal("99.70")), KEY).body()

        assertRequest("POST", "/api/bonds/7/redeem")
        assertBody("""{"quantity":40,"price":99.70}""")
        assertEquals(earlyRedemption, closed)
    }

    @Test
    fun redeemBond_sendsRedemptionDate() = runBlocking {
        helper(EARLY_JSON).redeemBond(7, RedeemBondRequest(1, BigDecimal("100.81"), "2026-12-10"), KEY)

        assertBody("""{"quantity":1,"price":100.81,"redemptionDate":"2026-12-10"}""")
    }

    @Test
    fun getBonds_readsSettlementsMissingRatesAndMaturityPaymentDate() = runBlocking {
        val bond = helper("[$SETTLED_JSON]").getBonds().body()!!.single()

        assertEquals(listOf(settlement, null), bond.periods.map { it.settlement })
        assertEquals(listOf(2, 3), bond.missingRates)
        assertEquals("2026-12-28", bond.maturityPaymentDate)
    }

    @Test
    fun getClosedBonds_readsSettlementsAndMaturityPaymentDate() = runBlocking {
        val closed = helper("[$SETTLED_CLOSED_JSON]").getClosedBonds().body()!!.single()

        assertEquals(listOf(settlement), closed.periods.map { it.settlement })
        assertEquals("2026-12-28", closed.maturityPaymentDate)
    }

    /** A period without a rate has a null source, and the field may also be left out. */
    @Test
    fun getBonds_readsRateSourceOfEachPeriod() = runBlocking {
        val bond = helper("[$RATE_SOURCES_JSON]").getBonds().body()!!.single()

        assertEquals(listOf("MANUAL", "NBP", "GUS", null, null), bond.periods.map { it.rateSource })
    }

    /** The API answers a deletion with 200 and no content at all. */
    @Test
    fun deleteBond_sendsDeleteAndAcceptsEmptyBody() = runBlocking {
        val response = helper("").deleteBond(7)

        assertRequest("DELETE", "/api/bonds/7")
        assertNull(sentRequest.body)
        assertTrue(response.isSuccessful)
    }

    @Test
    fun createBond_sendsRequestKeyHeader() = runBlocking {
        helper(TOS_JSON).createBond(keyRequest, KEY)

        assertRequest("POST", "/api/bonds")
        assertEquals(listOf(KEY), sentRequest.headers("Idempotency-Key"))
        assertBody("""{"accountId":1,"type":"TOS","quantity":3,"firstPeriodRate":4.40}""")
    }

    @Test
    fun redeemBond_sendsRequestKeyHeader() = runBlocking {
        helper(EARLY_JSON).redeemBond(7, RedeemBondRequest(1, BigDecimal("100.81")), KEY)

        assertRequest("POST", "/api/bonds/7/redeem")
        assertEquals(listOf(KEY), sentRequest.headers("Idempotency-Key"))
        assertBody("""{"quantity":1,"price":100.81}""")
    }

    @Test
    fun createBond_leavesOutHeaderWithoutKey() = runBlocking {
        service(TOS_JSON).createBond(keyRequest, null)

        assertRequest("POST", "/api/bonds")
        assertNull(sentRequest.header("Idempotency-Key"))
    }

    @Test
    fun redeemBond_leavesOutHeaderWithoutKey() = runBlocking {
        service(EARLY_JSON).redeemBond(7, RedeemBondRequest(1, BigDecimal("100.81")), null)

        assertRequest("POST", "/api/bonds/7/redeem")
        assertNull(sentRequest.header("Idempotency-Key"))
    }

    private val keyRequest =
        CreateBondRequest(accountId = 1, type = BondType.TOS, quantity = 3, firstPeriodRate = BigDecimal("4.40"))

    private fun assertRequest(method: String, path: String) {
        assertEquals(method, sentRequest.method)
        assertEquals(path, sentRequest.url.encodedPath)
    }

    private fun assertBody(expectedJson: String) {
        val buffer = Buffer().also { sentRequest.body!!.writeTo(it) }
        assertEquals(JsonParser().parse(expectedJson), JsonParser().parse(buffer.readUtf8()))
    }

    private fun helper(responseJson: String): BondApiHelper = BondApiHelperImpl(service(responseJson))

    private fun service(responseJson: String): BondApiService {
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
            .create(BondApiService::class.java)
    }

    private companion object {
        const val KEY = "bond-request-key-0001"
        const val TOS_FIELDS_WITHOUT_PERIODS = """"id":1,"accountId":1,"type":"TOS","series":"TOS1229","quantity":3"""
        const val TOS_FIELDS = """"id":1,"accountId":1,"type":"TOS","series":"TOS1229","quantity":3,"purchasedQuantity":3,
            "purchasePrice":100.00,"nominalValue":300.00,"purchaseDate":"2026-12-10","maturityDate":"2029-12-10",
            "recordedDate":"2026-12-26","margin":null,"earlyRedemptionFee":1.00,"missingRates":[],"deductedFromAccount":true,
            "maturityPaymentDate":"2029-12-10","periods":[
            {"number":1,"startDate":"2026-12-10","endDate":"2027-12-10","annualRate":4.40},
            {"number":2,"startDate":"2027-12-10","endDate":"2028-12-10","annualRate":4.40},
            {"number":3,"startDate":"2028-12-10","endDate":"2029-12-10","annualRate":4.40}]"""
        const val TOS_JSON = """{$TOS_FIELDS,"valuation":{"date":"2026-12-26","accruedInterest":0.57,
            "currentValue":300.57,"estimated":false,"ifRedeemedToday":{"available":true,"deduction":0.57,
            "grossProfit":0.00,"tax":0.00,"netProfit":0.00,"payout":300.00}}}"""
        const val LOSS_JSON = """{$TOS_FIELDS,"valuation":{"date":"2026-12-26","accruedInterest":12.00,
            "currentValue":10012.00,"estimated":true,"ifRedeemedToday":{"available":true,"deduction":50.00,
            "grossProfit":-38.00,"tax":0.00,"netProfit":-38.00,"payout":9962.00}}}"""
        const val MATURED_JSON = """{$TOS_FIELDS,"valuation":{"date":"2026-12-26","accruedInterest":13.20,
            "currentValue":313.20,"estimated":false,"ifRedeemedToday":null}}"""
        const val COI_JSON = """{"id":2,"accountId":1,"type":"COI","series":"COI1230","quantity":50,"purchasedQuantity":50,
            "purchasePrice":99.90,"nominalValue":5000.00,"purchaseDate":"2026-12-26","maturityDate":"2030-12-26",
            "recordedDate":"2026-12-26","margin":1.50,"earlyRedemptionFee":2.00,"missingRates":[],"deductedFromAccount":false,
            "maturityPaymentDate":"2030-12-26","periods":[
            {"number":1,"startDate":"2026-12-26","endDate":"2027-12-26","annualRate":4.75},
            {"number":2,"startDate":"2027-12-26","endDate":"2028-12-26","annualRate":null},
            {"number":3,"startDate":"2028-12-26","endDate":"2029-12-26","annualRate":null},
            {"number":4,"startDate":"2029-12-26","endDate":"2030-12-26","annualRate":null}],
            "valuation":{"date":"2026-12-26","accruedInterest":0.00,"currentValue":5000.00,"estimated":false,
            "ifRedeemedToday":{"available":false,"deduction":0.00,"grossProfit":5.00,"tax":0.95,"netProfit":4.05,
            "payout":4999.05}}}"""

        const val PARTLY_REDEEMED_JSON = """{"id":3,"accountId":1,"type":"ROR","series":"ROR1027","quantity":60,
            "purchasedQuantity":100,"purchasePrice":100.00,"nominalValue":6000.00,"purchaseDate":"2026-10-15",
            "maturityDate":"2027-10-15","recordedDate":"2026-10-15","margin":0.00,"earlyRedemptionFee":0.50,
            "deductedFromAccount":false,"periods":[
            {"number":1,"startDate":"2026-10-15","endDate":"2026-11-15","annualRate":4.00,"paymentDate":"2026-11-16"},
            {"number":2,"startDate":"2026-11-15","endDate":"2026-12-15","annualRate":null,"paymentDate":null}],
            "valuation":{"date":"2026-12-26","accruedInterest":0.00,"currentValue":6000.00,"estimated":false,
            "ifRedeemedToday":null}}"""
        const val EARLY_JSON = """{"redemptionId":12,"id":7,"accountId":1,"type":"ROR","series":"ROR1027",
            "quantity":40,"nominalValue":4000.00,"purchasedQuantity":100,"purchasePrice":100.00,
            "purchaseDate":"2026-10-15","maturityDate":"2027-10-15","recordedDate":"2026-10-15","margin":0.00,
            "earlyRedemptionFee":0.50,"periods":[{"number":1,"startDate":"2026-10-15","endDate":"2026-11-15",
            "annualRate":4.00,"paymentDate":"2026-11-16"}],"redemptionDate":"2026-12-10","price":99.70,
            "payout":3988.00,"netProfit":-12.00,"grossInterest":null,"tax":null,"maturityPaymentDate":"2027-10-15"}"""
        const val AT_MATURITY_JSON = """{"redemptionId":11,"id":8,"accountId":2,"type":"OTS","series":"OTS1226",
            "quantity":100,"nominalValue":10000.00,"purchasedQuantity":100,"purchasePrice":99.90,
            "purchaseDate":"2026-09-10","maturityDate":"2026-12-10","recordedDate":"2026-09-10","margin":null,
            "earlyRedemptionFee":null,"periods":[{"number":1,"startDate":"2026-09-10","endDate":"2026-12-10",
            "annualRate":2.00,"paymentDate":null}],"redemptionDate":"2026-12-10","price":null,"payout":10048.60,
            "netProfit":58.60,"grossInterest":60.00,"tax":11.40,"maturityPaymentDate":"2026-12-10"}"""

        const val SETTLED_PERIOD = """{"number":1,"startDate":"2026-10-15","endDate":"2026-11-15","annualRate":4.00,
            "paymentDate":"2026-11-16","settlement":{"date":"2026-11-16","grossInterest":33.00,"tax":6.27,
            "netInterest":26.73}}"""
        const val SETTLED_JSON = """{"id":3,"accountId":1,"type":"ROR","series":"ROR1226","quantity":100,
            "purchasedQuantity":100,"purchasePrice":100.00,"nominalValue":10000.00,"purchaseDate":"2025-12-26",
            "maturityDate":"2026-12-26","recordedDate":"2026-10-15","margin":0.00,"earlyRedemptionFee":0.50,
            "missingRates":[2,3],"deductedFromAccount":false,"maturityPaymentDate":"2026-12-28","periods":[$SETTLED_PERIOD,
            {"number":2,"startDate":"2026-11-15","endDate":"2026-12-15","annualRate":null,"paymentDate":null,
            "settlement":null}],
            "valuation":{"date":"2026-12-26","accruedInterest":0.00,"currentValue":10000.00,"estimated":false,
            "ifRedeemedToday":null}}"""
        const val SETTLED_CLOSED_JSON = """{"redemptionId":13,"id":3,"accountId":1,"type":"ROR","series":"ROR1226",
            "quantity":100,"nominalValue":10000.00,"purchasedQuantity":100,"purchasePrice":99.90,
            "purchaseDate":"2025-12-26","maturityDate":"2026-12-26","recordedDate":"2026-10-15","margin":0.00,
            "earlyRedemptionFee":0.50,"periods":[$SETTLED_PERIOD],"redemptionDate":"2026-12-28","price":null,
            "payout":10034.83,"netProfit":34.83,"grossInterest":43.00,"tax":8.17,
            "maturityPaymentDate":"2026-12-28"}"""
        const val RATE_SOURCES_JSON = """{$TOS_FIELDS_WITHOUT_PERIODS,"periods":[
            {"number":1,"startDate":"2026-12-10","endDate":"2027-12-10","annualRate":4.40,"rateSource":"MANUAL"},
            {"number":2,"startDate":"2027-12-10","endDate":"2028-12-10","annualRate":4.40,"rateSource":"NBP"},
            {"number":3,"startDate":"2028-12-10","endDate":"2029-12-10","annualRate":4.40,"rateSource":"GUS"},
            {"number":4,"startDate":"2029-12-10","endDate":"2030-12-10","annualRate":null,"rateSource":null},
            {"number":5,"startDate":"2030-12-10","endDate":"2031-12-10","annualRate":null}]}"""

        val settlement =
            BondSettlement("2026-11-16", BigDecimal("33.00"), BigDecimal("6.27"), BigDecimal("26.73"))

        val earlyRedemption = ClosedBond(
            redemptionId = 12,
            id = 7,
            accountId = 1,
            type = "ROR",
            series = "ROR1027",
            quantity = 40,
            nominalValue = BigDecimal("4000.00"),
            purchasedQuantity = 100,
            purchasePrice = BigDecimal("100.00"),
            purchaseDate = "2026-10-15",
            maturityDate = "2027-10-15",
            recordedDate = "2026-10-15",
            margin = BigDecimal("0.00"),
            earlyRedemptionFee = BigDecimal("0.50"),
            periods = listOf(BondPeriod(1, "2026-10-15", "2026-11-15", BigDecimal("4.00"), "2026-11-16")),
            redemptionDate = "2026-12-10",
            price = BigDecimal("99.70"),
            payout = BigDecimal("3988.00"),
            netProfit = BigDecimal("-12.00"),
            grossInterest = null,
            tax = null,
            maturityPaymentDate = "2027-10-15"
        )
        val maturityRedemption = ClosedBond(
            redemptionId = 11,
            id = 8,
            accountId = 2,
            type = "OTS",
            series = "OTS1226",
            quantity = 100,
            nominalValue = BigDecimal("10000.00"),
            purchasedQuantity = 100,
            purchasePrice = BigDecimal("99.90"),
            purchaseDate = "2026-09-10",
            maturityDate = "2026-12-10",
            recordedDate = "2026-09-10",
            margin = null,
            earlyRedemptionFee = null,
            periods = listOf(BondPeriod(1, "2026-09-10", "2026-12-10", BigDecimal("2.00"))),
            redemptionDate = "2026-12-10",
            price = null,
            payout = BigDecimal("10048.60"),
            netProfit = BigDecimal("58.60"),
            grossInterest = BigDecimal("60.00"),
            tax = BigDecimal("11.40"),
            maturityPaymentDate = "2026-12-10"
        )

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
            ),
            valuation = BondValuation(
                date = "2026-12-26",
                accruedInterest = BigDecimal("0.57"),
                currentValue = BigDecimal("300.57"),
                estimated = false,
                ifRedeemedToday = BondRedemption(
                    available = true,
                    deduction = BigDecimal("0.57"),
                    grossProfit = BigDecimal("0.00"),
                    tax = BigDecimal("0.00"),
                    netProfit = BigDecimal("0.00"),
                    payout = BigDecimal("300.00")
                )
            ),
            maturityPaymentDate = "2029-12-10",
            deductedFromAccount = true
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
            ),
            valuation = BondValuation(
                date = "2026-12-26",
                accruedInterest = BigDecimal("0.00"),
                currentValue = BigDecimal("5000.00"),
                estimated = false,
                ifRedeemedToday = BondRedemption(
                    available = false,
                    deduction = BigDecimal("0.00"),
                    grossProfit = BigDecimal("5.00"),
                    tax = BigDecimal("0.95"),
                    netProfit = BigDecimal("4.05"),
                    payout = BigDecimal("4999.05")
                )
            ),
            maturityPaymentDate = "2030-12-26",
            deductedFromAccount = false
        )
    }
}
