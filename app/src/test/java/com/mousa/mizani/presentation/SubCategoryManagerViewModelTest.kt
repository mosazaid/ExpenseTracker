package com.mousa.mizani.presentation

import com.mousa.mizani.R
import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.SubCategory
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.domain.repository.ICategoryRepository
import com.mousa.mizani.domain.repository.ITransactionRepository
import com.mousa.mizani.presentation.feature.categories.SubCategoryManagerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito
import java.util.Date

@OptIn(ExperimentalCoroutinesApi::class)
class SubCategoryManagerViewModelTest {

    private val categories: ICategoryRepository = Mockito.mock(ICategoryRepository::class.java)
    private val transactions: ITransactionRepository = Mockito.mock(ITransactionRepository::class.java)

    private val fuel = SubCategory(id = 1, categoryId = 10, name = "Fuel")
    private val car = SubCategory(id = 2, categoryId = 10, name = "Car")
    private val list = MutableStateFlow(listOf(fuel, car))

    private fun fuelTransaction() = Transaction(
        id = 1, amount = 5.0, description = "x", subDescription = "Fuel", date = Date(),
        type = TransactionType.EXPENSE, categoryId = 10, accountType = AccountType.CASH
    )

    @Before
    fun setUp() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        Mockito.`when`(categories.getSubCategories(10)).thenReturn(list)
        Mockito.`when`(transactions.getAllTransactionsSnapshot()).thenReturn(listOf(fuelTransaction()))
        Mockito.`when`(transactions.getAllSplitsSnapshot()).thenReturn(emptyList())
        Unit
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = SubCategoryManagerViewModel(categories, transactions).apply { open(10) }

    @Test
    fun `lists each subcategory with whether it is used`() {
        val items = viewModel().state.value.items

        assertEquals(listOf(fuel to true, car to false), items.map { it.subCategory to it.isUsed })
    }

    @Test
    fun `set translation saves the trimmed text`() = runBlocking {
        viewModel().setTranslation(fuel, "  وقود ")

        Mockito.verify(categories).setSubCategoryTranslation(1, "وقود")
    }

    @Test
    fun `a blank translation clears it`() = runBlocking {
        viewModel().setTranslation(fuel, "   ")

        Mockito.verify(categories).setSubCategoryTranslation(1, null)
    }

    @Test
    fun `delete removes only the chosen one`() = runBlocking {
        viewModel().delete(fuel)

        Mockito.verify(categories).deleteSubCategory(1)
        Mockito.verify(categories, Mockito.never()).deleteSubCategory(2)
    }

    @Test
    fun `delete unused skips one that became used after the preview`() = runBlocking {
        val viewModel = viewModel()
        val nowUsesCar = fuelTransaction().copy(id = 2, subDescription = "Car")
        Mockito.`when`(transactions.getAllTransactionsSnapshot())
            .thenReturn(listOf(fuelTransaction(), nowUsesCar))

        viewModel.deleteUnused(previewed = listOf(car))

        Mockito.verify(categories, Mockito.never()).deleteSubCategory(Mockito.anyLong())
    }

    @Test
    fun `delete unused never removes more than was previewed`() = runBlocking {
        val travel = SubCategory(id = 3, categoryId = 10, name = "Travel")
        val viewModel = viewModel()
        list.value = listOf(fuel, car, travel)

        viewModel.deleteUnused(previewed = listOf(car))

        Mockito.verify(categories).deleteSubCategory(2)
        Mockito.verify(categories, Mockito.never()).deleteSubCategory(3)
    }

    @Test
    fun `a failed delete shows an error instead of crashing`() = runBlocking {
        Mockito.`when`(categories.deleteSubCategory(2)).thenAnswer { throw IllegalStateException("disk") }
        val viewModel = viewModel()

        viewModel.delete(car)

        assertEquals(R.string.subcategory_delete_failed, viewModel.state.value.errorRes)
    }
}
