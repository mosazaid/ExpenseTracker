package com.mousa.mizani.presentation.feature.categories

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mousa.mizani.R
import com.mousa.mizani.data.database.entities.SubCategory
import com.mousa.mizani.domain.calculator.unusedSubCategories
import com.mousa.mizani.domain.repository.ICategoryRepository
import com.mousa.mizani.domain.repository.ITransactionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SubCategoryItem(val subCategory: SubCategory, val isUsed: Boolean)

data class SubCategoryManagerState(
    val items: List<SubCategoryItem> = emptyList(),
    val isLoading: Boolean = true,
    @StringRes val errorRes: Int? = null
) {
    val unused: List<SubCategory> get() = items.filterNot { it.isUsed }.map { it.subCategory }
}

/** Lists one category's subcategories and deletes them. Transactions are never changed. */
@HiltViewModel
class SubCategoryManagerViewModel @Inject constructor(
    private val categoryRepository: ICategoryRepository,
    private val transactionRepository: ITransactionRepository
) : ViewModel() {

    private val _state = MutableStateFlow(SubCategoryManagerState())
    val state: StateFlow<SubCategoryManagerState> = _state.asStateFlow()

    private var categoryId: Long? = null
    private var observer: Job? = null

    fun open(id: Long) {
        categoryId = id
        observer?.cancel()
        _state.value = SubCategoryManagerState()
        observer = viewModelScope.launch {
            guarded(R.string.subcategory_load_failed) {
                categoryRepository.getSubCategories(id).collect { subCategories ->
                    val unused = unusedAmong(subCategories).map { it.id }.toSet()
                    val items = subCategories.map { SubCategoryItem(it, isUsed = it.id !in unused) }
                    _state.update { it.copy(items = items, isLoading = false) }
                }
            }
        }
    }

    /** Saves the name shown in the other language; blank clears it. */
    fun setTranslation(subCategory: SubCategory, text: String) {
        val translation = text.trim().ifEmpty { null }
        viewModelScope.launch {
            guarded(R.string.subcategory_translation_failed) {
                categoryRepository.setSubCategoryTranslation(subCategory.id, translation)
            }
        }
    }

    fun delete(subCategory: SubCategory) {
        viewModelScope.launch {
            guarded(R.string.subcategory_delete_failed) {
                categoryRepository.deleteSubCategory(subCategory.id)
            }
        }
    }

    /** Deletes the [previewed] subcategories that are still unused; never any other. */
    fun deleteUnused(previewed: List<SubCategory>) {
        val id = categoryId ?: return
        viewModelScope.launch {
            guarded(R.string.subcategory_delete_failed) {
                val previewedIds = previewed.map { it.id }.toSet()
                val current = categoryRepository.getSubCategories(id).first()
                unusedAmong(current.filter { it.id in previewedIds })
                    .forEach { categoryRepository.deleteSubCategory(it.id) }
            }
        }
    }

    private suspend fun unusedAmong(subCategories: List<SubCategory>): List<SubCategory> =
        unusedSubCategories(
            subCategories,
            transactionRepository.getAllTransactionsSnapshot(),
            transactionRepository.getAllSplitsSnapshot()
        )

    private suspend fun guarded(@StringRes failure: Int, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(isLoading = false, errorRes = failure) }
        }
    }
}
