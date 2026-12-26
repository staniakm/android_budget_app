package com.example.internetapi.api

import com.example.internetapi.constant.Constant.BONDS
import com.example.internetapi.models.BondDetails
import com.example.internetapi.models.CreateBondRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import javax.inject.Inject

interface BondApiService {
    @GET(BONDS)
    suspend fun getBonds(): Response<List<BondDetails>>

    @POST(BONDS)
    suspend fun createBond(@Body request: CreateBondRequest): Response<BondDetails>
}

class BondApiHelperImpl @Inject constructor(private val apiService: BondApiService) : BondApiHelper {
    override suspend fun getBonds(): Response<List<BondDetails>> = apiService.getBonds()

    override suspend fun createBond(request: CreateBondRequest): Response<BondDetails> =
        apiService.createBond(request)
}

interface BondApiHelper {
    suspend fun getBonds(): Response<List<BondDetails>>
    suspend fun createBond(request: CreateBondRequest): Response<BondDetails>
}
