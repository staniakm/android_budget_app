package com.example.internetapi.repository

import com.example.internetapi.api.BondApiHelper
import com.example.internetapi.models.CreateBondRequest
import javax.inject.Inject

class BondRepository @Inject constructor(
    private val apiHelper: BondApiHelper
) {
    suspend fun getBonds() = apiHelper.getBonds()
    suspend fun createBond(request: CreateBondRequest) = apiHelper.createBond(request)
}
