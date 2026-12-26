package com.mousa.mizani.domain.gamification

import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionType
import java.util.Date
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/** Calendar days as plain numbers (days since 1 Jan 1970 in the user's time zone), for streaks. */
object EpochDays {
    fun of(date: Date, zone: TimeZone = TimeZone.getDefault()): Long {
        val local = date.time + zone.getOffset(date.time)
        return Math.floorDiv(local, TimeUnit.DAYS.toMillis(1))
    }

    /** Days with at least one income or expense entry. */
    fun entryDays(transactions: List<Transaction>, zone: TimeZone = TimeZone.getDefault()): Set<Long> =
        transactions.asSequence()
            .filter { it.type == TransactionType.EXPENSE || it.type == TransactionType.INCOME }
            .map { of(it.date, zone) }
            .toSet()
}
