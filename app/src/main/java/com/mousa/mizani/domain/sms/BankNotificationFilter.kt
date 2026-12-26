package com.mousa.mizani.domain.sms

import kotlin.math.abs

/** A transaction already waiting for review, for spotting the same one twice. */
data class RecentEntry(val amount: Double, val currency: String, val timestamp: Long)

/**
 * Decides which notifications are bank transactions (C1). It works for any bank: instead of a
 * list of senders it needs an amount, a money-movement word, and no sign of a one-time code.
 * Everything else is dropped without being stored.
 */
object BankNotificationFilter {
    /** A bank app and the SMS app often announce the same payment within a minute or two. */
    private const val DUPLICATE_WINDOW_MILLIS = 10 * 60 * 1000L
    private const val AMOUNT_TOLERANCE = 0.0005

    private val MONEY_WORDS = listOf(
        "purchase", "payment", "paid", "debited", "debit", "credited", "withdraw", "transfer",
        "transaction", "deposit", "salary", "pos ", "atm", "charged", "spent", "refund",
        "شراء", "خصم", "سحب", "إيداع", "ايداع", "حوالة", "تحويل", "دفع", "حركة", "راتب", "مشتريات", "عملية"
    )
    private val CODE_WORDS = listOf(
        "otp", "one-time", "one time", "verification code", "passcode", "activation code",
        "رمز التحقق", "كلمة المرور", "رمز التفعيل", "الرمز السري", "رمز التأكيد"
    )

    /** The transaction in a notification, or null when it is not one. */
    fun read(text: String, sender: String, body: String = ""): ParsedBankSms? {
        val combined = listOf(text, body).filter { it.isNotBlank() }.joinToString(" ").trim()
        val lower = combined.lowercase()
        if (CODE_WORDS.any { it in lower }) return null
        if (MONEY_WORDS.none { it in lower }) return null
        return BankSmsParser.parse(combined, sender)
    }

    fun isDuplicate(amount: Double, currency: String, timestamp: Long, recent: List<RecentEntry>): Boolean =
        recent.any {
            it.currency == currency &&
                abs(it.amount - amount) < AMOUNT_TOLERANCE &&
                abs(it.timestamp - timestamp) <= DUPLICATE_WINDOW_MILLIS
        }
}
