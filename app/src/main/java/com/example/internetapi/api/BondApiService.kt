package com.example.internetapi.api

import com.example.internetapi.constant.Constant.BONDS
import com.example.internetapi.models.BondDetails
import com.example.internetapi.models.ClosedBond
import com.example.internetapi.models.CreateBondRequest
import com.example.internetapi.models.RedeemBondRequest
import com.example.internetapi.models.UpdateBondRatesRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import javax.inject.Inject

interface BondApiService {
    @GET(BONDS)
    suspend fun getBonds(): Response<List<BondDetails>>

    @POST(BONDS)
    suspend fun createBond(
        @Body request: CreateBondRequest,
        @Header("Idempotency-Key") requestKey: String?
    ): Response<BondDetails>

    @PUT("$BONDS/{id}/rates")
    suspend fun updateRates(@Path("id") id: Long, @Body request: UpdateBondRatesRequest): Response<BondDetails>

    @GET("$BONDS/closed")
    suspend fun getClosedBonds(): Response<List<ClosedBond>>

    @POST("$BONDS/{id}/redeem")
    suspend fun redeemBond(
        @Path("id") id: Long,
        @Body request: RedeemBondRequest,
        @Header("Idempotency-Key") requestKey: String?
    ): Response<ClosedBond>

    @DELETE("$BONDS/{id}")
    suspend fun deleteBond(@Path("id") id: Long): Response<Unit>
}

class BondApiHelperImpl @Inject constructor(private val apiService: BondApiService) : BondApiHelper {
    override suspend fun getBonds(): Response<List<BondDetails>> = apiService.getBonds()

    override suspend fun createBond(request: CreateBondRequest, requestKey: String): Response<BondDetails> =
        apiService.createBond(request, requestKey)

    override suspend fun updateRates(id: Long, request: UpdateBondRatesRequest): Response<BondDetails> =
        apiService.updateRates(id, request)

    override suspend fun getClosedBonds(): Response<List<ClosedBond>> = apiService.getClosedBonds()

    override suspend fun redeemBond(
        id: Long,
        request: RedeemBondRequest,
        requestKey: String
    ): Response<ClosedBond> = apiService.redeemBond(id, request, requestKey)

    override suspend fun deleteBond(id: Long): Response<Unit> = apiService.deleteBond(id)
}

interface BondApiHelper {
    suspend fun getBonds(): Response<List<BondDetails>>
    suspend fun createBond(request: CreateBondRequest, requestKey: String): Response<BondDetails>
    suspend fun updateRates(id: Long, request: UpdateBondRatesRequest): Response<BondDetails>
    suspend fun getClosedBonds(): Response<List<ClosedBond>>
    suspend fun redeemBond(id: Long, request: RedeemBondRequest, requestKey: String): Response<ClosedBond>
    suspend fun deleteBond(id: Long): Response<Unit>
}
