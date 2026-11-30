package com.mousa.mizani.domain

import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.preferences.UserPreferences
import com.mousa.mizani.domain.calculator.BalanceCalculator
import com.mousa.mizani.domain.calculator.exceedsBalance
import com.mousa.mizani.domain.repository.ITransactionRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito

class MoneyComparisonTest {

    @Test
    fun `spending the exact balance is allowed despite binary rounding`() {
        val balance = 0.3 - 0.2 // 0.09999999999999998

        assertFalse(exceedsBalance(amount = 0.1, balance = balance))
    }

    @Test
    fun `spending more than the balance by the smallest coin is refused`() {
        assertTrue(exceedsBalance(amount = 10.001, balance = 10.0))
        assertTrue(exceedsBalance(amount = 10.01, balance = 10.0))
    }

    @Test
    fun `spending less than the balance is allowed`() {
        assertFalse(exceedsBalance(amount = 9.999, balance = 10.0))
    }

    @Test
    fun `any amount exceeds a negative balance`() {
        assertTrue(exceedsBalance(amount = 0.001, balance = -5.0))
    }

    @Test
    fun `an account spent to zero reports exactly zero`() = runBlocking {
        val repository = Mockito.mock(ITransactionRepository::class.java)
        val preferences = Mockito.mock(UserPreferences::class.java)
        Mockito.`when`(preferences.getOpeningCashBalance()).thenReturn(0.3)
        Mockito.`when`(repository.getTotalIncomeForAccount(AccountType.CASH)).thenReturn(0.0)
        Mockito.`when`(repository.getTotalExpenseForAccount(AccountType.CASH)).thenReturn(0.2)
        Mockito.`when`(repository.getTotalTransferOut(AccountType.CASH)).thenReturn(0.1)
        Mockito.`when`(repository.getTotalTransferIn(AccountType.CASH)).thenReturn(0.0)
        Mockito.`when`(repository.getTotalWalletMoveOut(AccountType.CASH)).thenReturn(0.0)
        Mockito.`when`(repository.getTotalWalletMoveIn(AccountType.CASH)).thenReturn(0.0)

        val balance = BalanceCalculator(repository, preferences).getAvailableBalance(AccountType.CASH)

        // Without cleanup this is -2.7e-17, which is shown as "-0.00".
        assertEquals("0.0", balance.toString())
    }
}
