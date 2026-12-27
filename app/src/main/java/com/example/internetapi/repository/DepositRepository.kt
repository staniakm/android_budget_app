package com.example.internetapi.repository

import com.example.internetapi.api.DepositApiHelper
import com.example.internetapi.models.CloseDepositRequest
import com.example.internetapi.models.CreateDepositRequest
import com.example.internetapi.models.UpdateDepositRequest
import javax.inject.Inject

class DepositRepository @Inject constructor(
    private val apiHelper: DepositApiHelper
) {
    suspend fun getDeposits() = apiHelper.getDeposits()
    suspend fun getClosedDeposits() = apiHelper.getClosedDeposits()
    suspend fun createDeposit(request: CreateDepositRequest, requestKey: String) =
        apiHelper.createDeposit(request, requestKey)
    suspend fun updateDeposit(id: Long, request: UpdateDepositRequest) = apiHelper.updateDeposit(id, request)
    suspend fun closeDeposit(id: Long, request: CloseDepositRequest) = apiHelper.closeDeposit(id, request)
}
