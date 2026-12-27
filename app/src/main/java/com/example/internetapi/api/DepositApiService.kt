package com.example.internetapi.api

import com.example.internetapi.constant.Constant.DEPOSITS
import com.example.internetapi.models.CloseDepositRequest
import com.example.internetapi.models.ClosedDeposit
import com.example.internetapi.models.CreateDepositRequest
import com.example.internetapi.models.DepositDetails
import com.example.internetapi.models.UpdateDepositRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import javax.inject.Inject

interface DepositApiService {
    @GET(DEPOSITS)
    suspend fun getDeposits(): Response<List<DepositDetails>>

    @GET("$DEPOSITS/closed")
    suspend fun getClosedDeposits(): Response<List<ClosedDeposit>>

    @POST(DEPOSITS)
    suspend fun createDeposit(
        @Body request: CreateDepositRequest,
        @Header("Idempotency-Key") requestKey: String?
    ): Response<DepositDetails>

    @PUT("$DEPOSITS/{id}")
    suspend fun updateDeposit(@Path("id") id: Long, @Body request: UpdateDepositRequest): Response<DepositDetails>

    @POST("$DEPOSITS/{id}/close")
    suspend fun closeDeposit(@Path("id") id: Long, @Body request: CloseDepositRequest): Response<ClosedDeposit>
}

class DepositApiHelperImpl @Inject constructor(private val apiService: DepositApiService) : DepositApiHelper {
    override suspend fun getDeposits(): Response<List<DepositDetails>> = apiService.getDeposits()

    override suspend fun getClosedDeposits(): Response<List<ClosedDeposit>> = apiService.getClosedDeposits()

    override suspend fun createDeposit(request: CreateDepositRequest, requestKey: String): Response<DepositDetails> =
        apiService.createDeposit(request, requestKey)

    override suspend fun updateDeposit(id: Long, request: UpdateDepositRequest): Response<DepositDetails> =
        apiService.updateDeposit(id, request)

    override suspend fun closeDeposit(id: Long, request: CloseDepositRequest): Response<ClosedDeposit> =
        apiService.closeDeposit(id, request)
}

interface DepositApiHelper {
    suspend fun getDeposits(): Response<List<DepositDetails>>
    suspend fun getClosedDeposits(): Response<List<ClosedDeposit>>
    suspend fun createDeposit(request: CreateDepositRequest, requestKey: String): Response<DepositDetails>
    suspend fun updateDeposit(id: Long, request: UpdateDepositRequest): Response<DepositDetails>
    suspend fun closeDeposit(id: Long, request: CloseDepositRequest): Response<ClosedDeposit>
}
