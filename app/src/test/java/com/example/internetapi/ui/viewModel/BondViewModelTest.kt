package com.example.internetapi.ui.viewModel

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import com.example.internetapi.api.BondApiHelper
import com.example.internetapi.api.Resource
import com.example.internetapi.models.BondDetails
import com.example.internetapi.models.BondPeriod
import com.example.internetapi.models.BondRate
import com.example.internetapi.models.BondType
import com.example.internetapi.models.BondValuation
import com.example.internetapi.models.ClosedBond
import com.example.internetapi.models.CreateBondRequest
import com.example.internetapi.models.RedeemBondRequest
import com.example.internetapi.models.Status
import com.example.internetapi.models.UpdateBondRatesRequest
import com.example.internetapi.repository.BondRepository
import kotlinx.coroutines.CompletableDeferred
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
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

private const val KEY = "bond-request-key-0001"

@OptIn(ExperimentalCoroutinesApi::class)
class BondViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val mainThread = newSingleThreadContext("BondTestMain")
    private val helper = FakeBondApiHelper()
    private val viewModel = BondViewModel(BondRepository(helper))

    private val request = CreateBondRequest(
        accountId = 1,
        type = BondType.TOS,
        quantity = 3,
        firstPeriodRate = BigDecimal("4.40"),
        earlyRedemptionFee = BigDecimal("1.00"),
        deductFromAccount = true
    )

    private val ratesRequest = UpdateBondRatesRequest(listOf(BondRate(2, BigDecimal("4.10"))))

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
    fun getBonds_emitsLoadingThenBonds() {
        val result = viewModel.getBonds()

        result.awaitUntilStatus(Status.LOADING)
        helper.release.complete(Unit)
        assertEquals(listOf(bond), result.awaitUntilStatus(Status.SUCCESS).data)
    }

    @Test
    fun createBond_emitsLoadingThenCreatedBond() {
        val result = viewModel.createBond(request, KEY)

        result.awaitUntilStatus(Status.LOADING)
        helper.release.complete(Unit)
        assertEquals(bond, result.awaitUntilStatus(Status.SUCCESS).data)
        assertEquals(listOf(request), helper.created)
    }

    @Test
    fun createBond_passesRequestKey() {
        helper.release.complete(Unit)

        viewModel.createBond(request, KEY).awaitUntilStatus(Status.SUCCESS)

        assertEquals(listOf(KEY), helper.createdKeys)
    }

    @Test
    fun redeemBond_passesRequestKey() {
        helper.release.complete(Unit)

        viewModel.redeemBond(7, RedeemBondRequest(2, BigDecimal("100.81")), KEY).awaitUntilStatus(Status.SUCCESS)

        assertEquals(listOf(KEY), helper.redeemedKeys)
    }

    @Test
    fun getBonds_emitsApiMessageOnError() {
        helper.failWith("Service unavailable")

        assertEquals("Service unavailable", viewModel.getBonds().awaitUntilStatus(Status.ERROR).message)
    }

    @Test
    fun createBond_emitsApiMessageOnError() {
        helper.failWith("Bond has already matured")

        assertEquals("Bond has already matured", viewModel.createBond(request, KEY).awaitUntilStatus(Status.ERROR).message)
    }

    @Test
    fun updateRates_emitsLoadingThenUpdatedBond() {
        val result = viewModel.updateRates(7, ratesRequest)

        result.awaitUntilStatus(Status.LOADING)
        helper.release.complete(Unit)
        assertEquals(bond, result.awaitUntilStatus(Status.SUCCESS).data)
        assertEquals(listOf(7L to ratesRequest), helper.updated)
    }

    @Test
    fun updateRates_emitsApiMessageOnError() {
        helper.failWith("Period 2 is already settled")

        assertEquals(
            "Period 2 is already settled",
            viewModel.updateRates(7, ratesRequest).awaitUntilStatus(Status.ERROR).message
        )
    }

    @Test
    fun getClosedBonds_emitsLoadingThenClosedBonds() {
        val result = viewModel.getClosedBonds()

        result.awaitUntilStatus(Status.LOADING)
        helper.release.complete(Unit)
        assertEquals(listOf(closedBond), result.awaitUntilStatus(Status.SUCCESS).data)
    }

    @Test
    fun getClosedBonds_emitsApiMessageOnError() {
        helper.failWith("Service unavailable")

        assertEquals("Service unavailable", viewModel.getClosedBonds().awaitUntilStatus(Status.ERROR).message)
    }

    @Test
    fun redeemBond_emitsLoadingThenClosedBond() {
        val redeemRequest = RedeemBondRequest(2, BigDecimal("100.81"), "2026-12-20")
        val result = viewModel.redeemBond(7, redeemRequest, KEY)

        result.awaitUntilStatus(Status.LOADING)
        helper.release.complete(Unit)
        assertEquals(closedBond, result.awaitUntilStatus(Status.SUCCESS).data)
        assertEquals(listOf(7L to redeemRequest), helper.redeemed)
    }

    @Test
    fun redeemBond_emitsApiMessageOnError() {
        helper.failWith("Not enough bonds")

        assertEquals(
            "Not enough bonds",
            viewModel.redeemBond(7, RedeemBondRequest(2, BigDecimal("100.81")), KEY).awaitUntilStatus(Status.ERROR).message
        )
    }

    @Test
    fun deleteBond_emitsLoadingThenSuccess() {
        val result = viewModel.deleteBond(7)

        result.awaitUntilStatus(Status.LOADING)
        helper.release.complete(Unit)
        result.awaitUntilStatus(Status.SUCCESS)
        assertEquals(listOf(7L), helper.deleted)
    }

    @Test
    fun deleteBond_emitsApiMessageOnError() {
        helper.failWith("Redeemed bond cannot be deleted")

        assertEquals(
            "Redeemed bond cannot be deleted",
            viewModel.deleteBond(7).awaitUntilStatus(Status.ERROR).message
        )
    }

    private fun <T> LiveData<Resource<T>>.awaitUntilStatus(target: Status): Resource<T> {
        var result: Resource<T>? = null
        val latch = CountDownLatch(1)
        val observer = Observer<Resource<T>> { value ->
            if (value.status == target) {
                result = value
                latch.countDown()
            }
        }

        observeForever(observer)
        val completed = latch.await(2, TimeUnit.SECONDS)
        removeObserver(observer)
        assertTrue("Timed out waiting for LiveData emissions", completed)
        return result!!
    }
}

private val bond = BondDetails(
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
    periods = listOf(BondPeriod(1, "2026-12-10", "2027-12-10", BigDecimal("4.40"))),
    valuation = BondValuation("2026-12-26", BigDecimal("0.57"), BigDecimal("300.57"), false, null)
)

private val closedBond = ClosedBond(
    redemptionId = 5,
    id = 1,
    accountId = 1,
    type = "TOS",
    series = "TOS1229",
    quantity = 2,
    nominalValue = BigDecimal("200.00"),
    purchasedQuantity = 3,
    purchasePrice = BigDecimal("100.00"),
    purchaseDate = "2026-12-10",
    maturityDate = "2029-12-10",
    recordedDate = "2026-12-10",
    margin = null,
    earlyRedemptionFee = BigDecimal("1.00"),
    periods = listOf(BondPeriod(1, "2026-12-10", "2027-12-10", BigDecimal("4.40"))),
    redemptionDate = "2026-12-20",
    price = BigDecimal("100.81"),
    payout = BigDecimal("201.62"),
    netProfit = BigDecimal("1.62"),
    grossInterest = null,
    tax = null
)

private class FakeBondApiHelper : BondApiHelper {
    /** Holds responses back until completed, so LOADING can be observed. */
    val release = CompletableDeferred<Unit>()
    val created = mutableListOf<CreateBondRequest>()
    val createdKeys = mutableListOf<String>()
    val redeemedKeys = mutableListOf<String>()
    val updated = mutableListOf<Pair<Long, UpdateBondRatesRequest>>()
    val redeemed = mutableListOf<Pair<Long, RedeemBondRequest>>()
    val deleted = mutableListOf<Long>()
    private var failure: String? = null

    fun failWith(message: String) {
        failure = """{"code":"BAD_REQUEST","message":"$message"}"""
        release.complete(Unit)
    }

    override suspend fun getBonds(): Response<List<BondDetails>> = respond(listOf(bond))

    override suspend fun createBond(request: CreateBondRequest, requestKey: String): Response<BondDetails> {
        created += request
        createdKeys += requestKey
        return respond(bond)
    }

    override suspend fun updateRates(id: Long, request: UpdateBondRatesRequest): Response<BondDetails> {
        updated += id to request
        return respond(bond)
    }

    override suspend fun deleteBond(id: Long): Response<Unit> {
        deleted += id
        return respond(Unit)
    }

    override suspend fun getClosedBonds(): Response<List<ClosedBond>> = respond(listOf(closedBond))

    override suspend fun redeemBond(
        id: Long,
        request: RedeemBondRequest,
        requestKey: String
    ): Response<ClosedBond> {
        redeemed += id to request
        redeemedKeys += requestKey
        return respond(closedBond)
    }

    private suspend fun <T> respond(value: T): Response<T> {
        release.await()
        return failure?.let { Response.error(400, ResponseBody.create(null, it)) } ?: Response.success(value)
    }
}
