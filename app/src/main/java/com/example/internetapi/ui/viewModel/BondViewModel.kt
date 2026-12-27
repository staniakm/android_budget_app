package com.example.internetapi.ui.viewModel

import androidx.lifecycle.LiveData
import com.example.internetapi.api.Resource
import com.example.internetapi.functions.ViewModelDataFunction
import com.example.internetapi.models.BondDetails
import com.example.internetapi.models.ClosedBond
import com.example.internetapi.models.CreateBondRequest
import com.example.internetapi.models.RedeemBondRequest
import com.example.internetapi.models.UpdateBondRatesRequest
import com.example.internetapi.repository.BondRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class BondViewModel @Inject constructor(private val bondRepository: BondRepository) : ViewModelDataFunction() {

    fun getBonds(): LiveData<Resource<List<BondDetails>>> {
        return executeLiveDataList { bondRepository.getBonds() }
    }

    fun createBond(request: CreateBondRequest, requestKey: String): LiveData<Resource<BondDetails>> {
        return executeLiveDataSingle { bondRepository.createBond(request, requestKey) }
    }

    fun updateRates(id: Long, request: UpdateBondRatesRequest): LiveData<Resource<BondDetails>> {
        return executeLiveDataSingle { bondRepository.updateRates(id, request) }
    }

    fun getClosedBonds(): LiveData<Resource<List<ClosedBond>>> {
        return executeLiveDataList { bondRepository.getClosedBonds() }
    }

    fun redeemBond(id: Long, request: RedeemBondRequest, requestKey: String): LiveData<Resource<ClosedBond>> {
        return executeLiveDataSingle { bondRepository.redeemBond(id, request, requestKey) }
    }

    fun deleteBond(id: Long): LiveData<Resource<Unit>> {
        return executeLiveDataSingle { bondRepository.deleteBond(id) }
    }
}
