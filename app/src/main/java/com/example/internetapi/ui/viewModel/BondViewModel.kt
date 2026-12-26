package com.example.internetapi.ui.viewModel

import androidx.lifecycle.LiveData
import com.example.internetapi.api.Resource
import com.example.internetapi.functions.ViewModelDataFunction
import com.example.internetapi.models.BondDetails
import com.example.internetapi.models.CreateBondRequest
import com.example.internetapi.repository.BondRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class BondViewModel @Inject constructor(private val bondRepository: BondRepository) : ViewModelDataFunction() {

    fun getBonds(): LiveData<Resource<List<BondDetails>>> {
        return executeLiveDataList { bondRepository.getBonds() }
    }

    fun createBond(request: CreateBondRequest): LiveData<Resource<BondDetails>> {
        return executeLiveDataSingle { bondRepository.createBond(request) }
    }
}
