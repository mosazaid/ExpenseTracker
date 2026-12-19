package com.mousa.mizani.domain

import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.domain.sms.BankNotificationFilter
import com.mousa.mizani.domain.sms.RecentEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BankNotificationFilterTest {

    @Test
    fun `reads a card purchase from any bank, English or Arabic`() {
        val english = BankNotificationFilter.read("Purchase of JOD 12.500 at CARREFOUR with card ending 1234", "My Bank")
        assertEquals(12.5, english?.amount ?: 0.0, 0.0001)

        val arabic = BankNotificationFilter.read("تم خصم مبلغ 7.250 دينار من حسابك لدى صيدلية النهدي", "مصرفي")
        assertEquals(7.25, arabic?.amount ?: 0.0, 0.0001)
    }

    @Test
    fun `salary and deposits are read as income`() {
        val salary = BankNotificationFilter.read("Your account has been credited with JOD 850.000 salary", "Bank")
        assertEquals(TransactionType.INCOME, salary?.transactionType)
    }

    @Test
    fun `one-time codes, offers and plain messages are ignored`() {
        assertNull(BankNotificationFilter.read("Your OTP for purchase of JOD 20.000 is 482913", "Bank"))
        assertNull(BankNotificationFilter.read("رمز التحقق 5521 لعملية شراء بمبلغ 20 دينار", "Bank"))
        assertNull(BankNotificationFilter.read("Get JOD 10 off your next order! Limited offer", "Shop"))
        assertNull(BankNotificationFilter.read("See you at 5, bring 20 JOD for the gift", "Ahmad"))
    }

    @Test
    fun `the same transaction from the bank app and the SMS app is kept once`() {
        val now = 1_000_000L
        val recent = listOf(RecentEntry(amount = 12.5, currency = "JOD", timestamp = now - 60_000))
        assertTrue(BankNotificationFilter.isDuplicate(12.5, "JOD", now, recent))
        assertFalse(BankNotificationFilter.isDuplicate(12.5, "JOD", now + 20 * 60_000, recent))
        assertFalse(BankNotificationFilter.isDuplicate(13.0, "JOD", now, recent))
    }

    @Test
    fun `title and text are read together`() {
        assertNotNull(BankNotificationFilter.read("Card purchase", "Bank", body = "JOD 4.000 at Costa ending 9876"))
    }
}
