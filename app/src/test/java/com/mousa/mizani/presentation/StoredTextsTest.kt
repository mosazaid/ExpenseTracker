package com.mousa.mizani.presentation

import com.mousa.mizani.R
import com.mousa.mizani.presentation.common.StoredTexts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StoredTextsTest {

    @Test
    fun `default descriptions the app saves are recognised exactly`() {
        assertEquals(StoredTexts.Match(R.string.stored_deposit_inflow), StoredTexts.match("Deposit Inflow"))
        assertEquals(StoredTexts.Match(R.string.stored_to_wallet), StoredTexts.match("To wallet"))
        assertEquals(StoredTexts.Match(R.string.stored_card_purchase), StoredTexts.match("Card Purchase"))
        assertEquals(StoredTexts.Match(R.string.stored_fully_paid), StoredTexts.match("Fully Paid"))
    }

    @Test
    fun `prefixed defaults keep the user's own part as the argument`() {
        assertEquals(
            StoredTexts.Match(R.string.stored_loan_payment, "House loan"),
            StoredTexts.match("Loan payment: House loan")
        )
        assertEquals(StoredTexts.Match(R.string.stored_debt_repayment, "Ali"), StoredTexts.match("Debt Repayment: Ali"))
        assertEquals(StoredTexts.Match(R.string.stored_partial, "40/100"), StoredTexts.match("Partial: 40/100"))
        assertEquals(StoredTexts.Match(R.string.stored_settled_debt, "12"), StoredTexts.match("Settled debt #12"))
    }

    @Test
    fun `text the user typed is left alone`() {
        assertNull(StoredTexts.match("Lunch with team"))
        assertNull(StoredTexts.match("deposit inflow"))
        assertNull(StoredTexts.match("Loan payment: "))
        assertNull(StoredTexts.match(""))
    }
}
