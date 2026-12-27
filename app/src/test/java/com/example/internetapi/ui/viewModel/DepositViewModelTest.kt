package com.example.internetapi.ui.viewModel

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import com.example.internetapi.api.DepositApiHelper
import com.example.internetapi.api.Resource
import com.example.internetapi.models.CloseDepositRequest
import com.example.internetapi.models.ClosedDeposit
import com.example.internetapi.models.CreateDepositRequest
import com.example.internetapi.models.DepositDetails
import com.example.internetapi.models.DepositProfit
import com.example.internetapi.models.Status
import com.example.internetapi.models.UpdateDepositRequest
import com.example.internetapi.repository.DepositRepository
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

private const val KEY = "deposit-request-key-0001"

@OptIn(ExperimentalCoroutinesApi::class)
class DepositViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val mainThread = newSingleThreadContext("DepositTestMain")
    private val helper = FakeDepositApiHelper()
    private val viewModel = DepositViewModel(DepositRepository(helper))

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
    fun getDeposits_emitsActiveDeposits() {
        assertEquals(listOf(deposit), viewModel.getDeposits().awaitUntilStatus(Status.SUCCESS).data)
    }

    @Test
    fun getClosedDeposits_emitsClosedDeposits() {
        assertEquals(listOf(closedDeposit), viewModel.getClosedDeposits().awaitUntilStatus(Status.SUCCESS).data)
    }

    @Test
    fun createDeposit_passesRequest() {
        val request = createRequest()

        assertEquals(deposit, viewModel.createDeposit(request, KEY).awaitUntilStatus(Status.SUCCESS).data)
        assertEquals(request, helper.created)
    }

    @Test
    fun createDeposit_passesRequestKey() {
        viewModel.createDeposit(createRequest(), KEY).awaitUntilStatus(Status.SUCCESS)

        assertEquals(KEY, helper.createdKey)
    }

    @Test
    fun updateAutoRenew_passesIdAndValue() {
        assertEquals(deposit, viewModel.updateAutoRenew(5, false).awaitUntilStatus(Status.SUCCESS).data)
        assertEquals(5L to UpdateDepositRequest(false), helper.updated)
    }

    @Test
    fun closeDeposit_passesIdAndBankValues() {
        val request = CloseDepositRequest(BigDecimal("20.00"), BigDecimal("3.80"))

        assertEquals(closedDeposit, viewModel.closeDeposit(5, request).awaitUntilStatus(Status.SUCCESS).data)
        assertEquals(5L to request, helper.closed)
    }

    @Test
    fun createDeposit_emitsApiMessageOnError() {
        helper.failure = """{"code":"BAD_REQUEST","message":"Account does not exist or has insufficient funds"}"""

        val resource = viewModel.createDeposit(createRequest(), KEY).awaitUntilStatus(Status.ERROR)

        assertEquals("Account does not exist or has insufficient funds", resource.message)
    }

    private fun createRequest() = CreateDepositRequest(
        name = "Lokata",
        accountId = 2,
        amount = BigDecimal("10000.00"),
        annualRate = BigDecimal("5.25"),
        endDate = "2027-03-01"
    )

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

private val profit = DepositProfit(BigDecimal("20.00"), BigDecimal("3.80"), BigDecimal("16.20"), BigDecimal("10016.20"))

private val deposit = DepositDetails(
    id = 5,
    name = "Lokata",
    accountId = 2,
    amount = BigDecimal("10000.00"),
    annualRate = BigDecimal("5.25"),
    startDate = "2026-12-01",
    endDate = "2027-03-01",
    autoRenew = false,
    earlyCloseInterestPercent = BigDecimal("50.00"),
    atMaturity = profit,
    accruedInterest = BigDecimal("20.00"),
    ifClosedToday = profit,
    lostNetInterest = BigDecimal("0.00")
)

private val closedDeposit = ClosedDeposit(
    id = 5,
    name = "Lokata",
    accountId = 2,
    amount = BigDecimal("10000.00"),
    annualRate = BigDecimal("5.25"),
    startDate = "2026-12-01",
    endDate = "2027-03-01",
    closedDate = "2026-12-26",
    grossInterest = BigDecimal("20.00"),
    tax = BigDecimal("3.80"),
    netInterest = BigDecimal("16.20"),
    payout = BigDecimal("10016.20"),
    renewedDepositId = null
)

private class FakeDepositApiHelper : DepositApiHelper {
    var failure: String? = null
    var created: CreateDepositRequest? = null
    var createdKey: String? = null
    var updated: Pair<Long, UpdateDepositRequest>? = null
    var closed: Pair<Long, CloseDepositRequest>? = null

    override suspend fun getDeposits(): Response<List<DepositDetails>> = respond(listOf(deposit))

    override suspend fun getClosedDeposits(): Response<List<ClosedDeposit>> = respond(listOf(closedDeposit))

    override suspend fun createDeposit(request: CreateDepositRequest, requestKey: String): Response<DepositDetails> {
        created = request
        createdKey = requestKey
        return respond(deposit)
    }

    override suspend fun updateDeposit(id: Long, request: UpdateDepositRequest): Response<DepositDetails> {
        updated = id to request
        return respond(deposit)
    }

    override suspend fun closeDeposit(id: Long, request: CloseDepositRequest): Response<ClosedDeposit> {
        closed = id to request
        return respond(closedDeposit)
    }

    private fun <T> respond(value: T): Response<T> =
        failure?.let { Response.error(400, ResponseBody.create(null, it)) } ?: Response.success(value)
}
