package com.example.internetapi.ui.viewModel

import androidx.lifecycle.LiveData
import com.example.internetapi.api.Resource
import com.example.internetapi.functions.ViewModelDataFunction
import com.example.internetapi.models.CloseDepositRequest
import com.example.internetapi.models.ClosedDeposit
import com.example.internetapi.models.CreateDepositRequest
import com.example.internetapi.models.DepositDetails
import com.example.internetapi.models.UpdateDepositRequest
import com.example.internetapi.repository.DepositRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class DepositViewModel @Inject constructor(private val depositRepository: DepositRepository) :
    ViewModelDataFunction() {

    fun getDeposits(): LiveData<Resource<List<DepositDetails>>> {
        return executeLiveDataList { depositRepository.getDeposits() }
    }

    fun getClosedDeposits(): LiveData<Resource<List<ClosedDeposit>>> {
        return executeLiveDataList { depositRepository.getClosedDeposits() }
    }

    fun createDeposit(request: CreateDepositRequest, requestKey: String): LiveData<Resource<DepositDetails>> {
        return executeLiveDataSingle { depositRepository.createDeposit(request, requestKey) }
    }

    fun updateAutoRenew(id: Long, autoRenew: Boolean): LiveData<Resource<DepositDetails>> {
        return executeLiveDataSingle { depositRepository.updateDeposit(id, UpdateDepositRequest(autoRenew)) }
    }

    fun closeDeposit(id: Long, request: CloseDepositRequest): LiveData<Resource<ClosedDeposit>> {
        return executeLiveDataSingle { depositRepository.closeDeposit(id, request) }
    }
}
