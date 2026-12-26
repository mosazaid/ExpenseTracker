package com.mousa.mizani.domain.calculator

import com.mousa.mizani.data.database.entities.RecurringTransaction
import com.mousa.mizani.data.database.entities.TransactionType
import java.util.Date

/** One dated item in the payday calendar (C3). */
data class CalendarEntry(
    val date: Date,
    val recurringId: Long,
    val description: String,
    val amount: Double,
    val type: TransactionType,
    val categoryId: Long?,
    /** Due before the window started and not recorded yet. */
    val isOverdue: Boolean = false
)

object PaydayCalendar {
    /** Daily items would fill every row; a window holds at most this many of one item. */
    private const val MAX_PER_ITEM = 40

    /**
     * Each active item's due dates from [from] to [until], soonest first. An item still due from
     * before [from] shows once, on its own date, marked overdue.
     */
    fun upcoming(items: List<RecurringTransaction>, from: Date, until: Date): List<CalendarEntry> =
        items.filter { it.isActive }
            .flatMap { item -> datesFor(item, from, until).map { entryFor(item, it, from) } }
            .sortedWith(compareBy({ it.date }, { it.recurringId }))

    private fun datesFor(item: RecurringTransaction, from: Date, until: Date): List<Date> {
        val overdue = item.nextDueDate.takeIf { it.before(from) }
        val upcoming = generateSequence(item) { it.advanced() }
            .map { it.nextDueDate }
            .dropWhile { it.before(from) }
            .takeWhile { !it.after(until) }
            .take(MAX_PER_ITEM)
            .toList()
        return listOfNotNull(overdue) + upcoming.takeIf { overdue == null }.orEmpty()
    }

    private fun entryFor(item: RecurringTransaction, date: Date, from: Date) = CalendarEntry(
        date = date,
        recurringId = item.id,
        description = item.description,
        amount = item.amount,
        type = item.type,
        categoryId = item.categoryId,
        isOverdue = date.before(from)
    )
}
