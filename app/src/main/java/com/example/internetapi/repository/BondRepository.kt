package com.example.internetapi.repository

import com.example.internetapi.api.BondApiHelper
import com.example.internetapi.models.CreateBondRequest
import com.example.internetapi.models.RedeemBondRequest
import com.example.internetapi.models.UpdateBondRatesRequest
import javax.inject.Inject

class BondRepository @Inject constructor(
    private val apiHelper: BondApiHelper
) {
    suspend fun getBonds() = apiHelper.getBonds()
    suspend fun createBond(request: CreateBondRequest, requestKey: String) =
        apiHelper.createBond(request, requestKey)
    suspend fun updateRates(id: Long, request: UpdateBondRatesRequest) = apiHelper.updateRates(id, request)
    suspend fun getClosedBonds() = apiHelper.getClosedBonds()
    suspend fun redeemBond(id: Long, request: RedeemBondRequest, requestKey: String) =
        apiHelper.redeemBond(id, request, requestKey)
    suspend fun deleteBond(id: Long) = apiHelper.deleteBond(id)
}
