package com.example.internetapi.ui.viewModel

import androidx.lifecycle.LiveData
import com.example.internetapi.api.Resource
import com.example.internetapi.functions.ViewModelDataFunction
import com.example.internetapi.models.Assortment
import com.example.internetapi.models.AssortmentCategoryRequest
import com.example.internetapi.models.Category
import com.example.internetapi.models.CategoryDetails
import com.example.internetapi.models.CategoryName
import com.example.internetapi.repository.CategoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class CategoryViewModel @Inject constructor(private val categoryRepository: CategoryRepository) :
    ViewModelDataFunction() {

    fun getCategories(): LiveData<Resource<List<Category>>> {
        return executeLiveDataList { categoryRepository.getCategories() }
    }

    fun getCategoryDetails(categoryId: Int): LiveData<Resource<List<CategoryDetails>>> {
        return executeLiveDataList { categoryRepository.getCategoryDetails(categoryId) }
    }

    fun getAllCategories(): LiveData<Resource<List<CategoryName>>> {
        return executeLiveDataList { categoryRepository.getAllCategories() }
    }

    fun changeCategory(assortmentId: Long, categoryId: Int): LiveData<Resource<Assortment>> {
        return executeLiveDataSingle {
            categoryRepository.changeCategory(AssortmentCategoryRequest(assortmentId, categoryId.toLong()))
        }
    }
}
