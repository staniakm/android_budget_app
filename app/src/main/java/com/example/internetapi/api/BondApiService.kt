package com.example.internetapi.api

import com.example.internetapi.constant.Constant.BONDS
import com.example.internetapi.models.BondDetails
import com.example.internetapi.models.CreateBondRequest
import com.example.internetapi.models.UpdateBondRatesRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import javax.inject.Inject

interface BondApiService {
    @GET(BONDS)
    suspend fun getBonds(): Response<List<BondDetails>>

    @POST(BONDS)
    suspend fun createBond(@Body request: CreateBondRequest): Response<BondDetails>

    @PUT("$BONDS/{id}/rates")
    suspend fun updateRates(@Path("id") id: Long, @Body request: UpdateBondRatesRequest): Response<BondDetails>
}

class BondApiHelperImpl @Inject constructor(private val apiService: BondApiService) : BondApiHelper {
    override suspend fun getBonds(): Response<List<BondDetails>> = apiService.getBonds()

    override suspend fun createBond(request: CreateBondRequest): Response<BondDetails> =
        apiService.createBond(request)

    override suspend fun updateRates(id: Long, request: UpdateBondRatesRequest): Response<BondDetails> =
        apiService.updateRates(id, request)
}

interface BondApiHelper {
    suspend fun getBonds(): Response<List<BondDetails>>
    suspend fun createBond(request: CreateBondRequest): Response<BondDetails>
    suspend fun updateRates(id: Long, request: UpdateBondRatesRequest): Response<BondDetails>
}
