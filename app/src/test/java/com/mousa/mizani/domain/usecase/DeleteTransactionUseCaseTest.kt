package com.mousa.mizani.domain.usecase

import com.mousa.mizani.data.database.entities.RecurringTransaction
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.domain.repository.ITransactionRepository
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.withSettings
import org.mockito.stubbing.Answer
import java.io.IOException
import java.util.Date

/** Deleting an entry made from a recurring item makes its period due again. */
class DeleteTransactionUseCaseTest {

    private val december = dateOf(2026, 12, 24)
    private val january = dateOf(2027, 1, 24)
    private val february = dateOf(2027, 2, 24)

    private val saved = mutableListOf<Transaction>()
    private var deleteFailure: Throwable? = null

    // In-memory transactions table.
    private val transactions: ITransactionRepository = mock(
        ITransactionRepository::class.java,
        withSettings().defaultAnswer(Answer { call ->
            when (call.method.name) {
                "deleteTransaction" -> {
                    deleteFailure?.let { throw it }
                    saved.removeAll { it.id == call.getArgument<Transaction>(0).id }
                    Unit
                }
                "getTransactionsForRecurringFlow" -> flowOf(saved.toList())
                "getTransactionById" -> saved.find { it.id == call.getArgument<Long>(0) }
                "getTotalReimbursedAmountForExpense" ->
                    saved.filter { it.linkedExpenseId == call.getArgument<Long>(0) }.sumOf { it.amount }
                "setDebtSettled" -> {
                    saved.replaceAll {
                        if (it.id == call.getArgument<Long>(0)) it.copy(isDebtSettled = call.getArgument(1)) else it
                    }
                    Unit
                }
                else -> null
            }
        })
    )

    private fun settledDebt() = entry(1, december, recurringId = null).copy(amount = 30.0, isDebtSettled = true)
        .also { saved[0] = it }

    private fun repayment(id: Long, amount: Double) = entry(id, december, recurringId = null)
        .copy(amount = amount, linkedExpenseId = 1).also { saved[saved.lastIndex] = it }

    private fun salary(due: Date, autoAdd: Boolean = false) =
        recurringItem(3, autoAdd = autoAdd, type = TransactionType.INCOME, nextDueDate = due).copy(anchorDay = 24)

    private fun entry(id: Long, date: Date, recurringId: Long? = 3) = Transaction(
        id = id, amount = 10.0, description = "Salary", date = date, type = TransactionType.INCOME,
        categoryId = null, accountType = salary(date).accountType, recurringId = recurringId
    ).also { saved += it }

    private fun useCase(repository: FakeRecurringRepository) = DeleteTransactionUseCase(
        transactions, repository, RecurringScheduleLock(), FakeTransactionRunner(repository)
    )

    private fun FakeRecurringRepository.due(): Date = items.getValue(3L).nextDueDate

    private fun repositoryWith(item: RecurringTransaction) = FakeRecurringRepository(item)

    @Test
    fun `deleting the latest entry makes its period due again`() = runTest {
        val repository = repositoryWith(salary(due = january))
        entry(1, dateOf(2026, 11, 26))
        val latest = entry(2, dateOf(2026, 12, 26))

        useCase(repository)(latest)

        assertEquals(december, repository.due())
        assertEquals(listOf(1L), saved.map { it.id })
    }

    @Test
    fun `two entries added on one day give both periods back in either order`() = runTest {
        for (order in listOf(listOf(0, 1), listOf(1, 0))) {
            saved.clear()
            val repository = repositoryWith(salary(due = february))
            val entries = listOf(entry(1, dateOf(2026, 12, 26)), entry(2, dateOf(2026, 12, 26)))

            order.forEach { useCase(repository)(entries[it]) }

            assertEquals(december, repository.due())
        }
    }

    @Test
    fun `deleting an old entry keeps the schedule`() = runTest {
        val repository = repositoryWith(salary(due = january))
        val old = entry(1, dateOf(2026, 11, 26))
        entry(2, dateOf(2026, 12, 26))

        useCase(repository)(old)

        assertEquals(january, repository.due())
        assertEquals(listOf(2L), saved.map { it.id })
    }

    @Test
    fun `an unlinked entry with the same name does not count as a later one`() = runTest {
        val repository = repositoryWith(salary(due = january))
        val latest = entry(1, dateOf(2026, 12, 24))
        entry(2, dateOf(2026, 12, 26), recurringId = null)

        useCase(repository)(latest)

        assertEquals(december, repository.due())
    }

    @Test
    fun `an automatic item is not made due again, or it would be added right back`() = runTest {
        val repository = repositoryWith(salary(due = january, autoAdd = true))

        useCase(repository)(entry(1, december))

        assertEquals(january, repository.due())
        assertEquals(emptyList<Transaction>(), saved)
    }

    @Test
    fun `an ordinary entry or one whose item is gone is only deleted`() = runTest {
        val repository = repositoryWith(salary(due = january))

        useCase(repository)(entry(1, december, recurringId = null))
        useCase(repository)(entry(2, december, recurringId = 99))

        assertEquals(emptyList<Transaction>(), saved)
        assertEquals(emptyList<Any>(), repository.writes)
    }

    @Test
    fun `a failed delete leaves the schedule as it was`() = runTest {
        val repository = repositoryWith(salary(due = january))
        val latest = entry(1, december)
        deleteFailure = IOException("disk")

        val failure = runCatching { useCase(repository)(latest) }.exceptionOrNull()

        assertEquals(IOException::class.java, failure?.javaClass)
        assertEquals(january, repository.due())
    }

    @Test
    fun `deleting a repayment that settled a debt makes the debt outstanding again`() = runTest {
        settledDebt()
        repayment(2, amount = 10.0)
        val last = repayment(3, amount = 20.0)

        useCase(FakeRecurringRepository())(last)

        assertEquals(false, saved.first { it.id == 1L }.isDebtSettled)
    }

    @Test
    fun `a debt forgiven before it was fully repaid stays settled`() = runTest {
        settledDebt()
        val partial = repayment(2, amount = 10.0)

        useCase(FakeRecurringRepository())(partial)

        assertEquals(true, saved.first { it.id == 1L }.isDebtSettled)
    }
}
