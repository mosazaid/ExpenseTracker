package com.mousa.mizani.domain.calculator

import com.mousa.mizani.data.database.dao.PaidLoanInfo
import com.mousa.mizani.data.database.entities.RecurringTransaction
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.domain.model.MonthlyLoanItem
import java.util.Date
import kotlin.math.max

enum class FixedCostKind { LOAN, RECURRING }

/**
 * A cost that comes every month by itself: a loan payment or a recurring expense. It belongs to
 * Loans or Recurring; the plan only shows it, and keeps showing it after it is paid (ADR-006).
 */
data class FixedCost(
    val kind: FixedCostKind,
    /** Loan payment id or recurring item id; unique within [kind]. */
    val id: Long,
    val name: String,
    val planned: Double,
    val paid: Double
) {
    val remaining: Double get() = max(0.0, planned - paid)
    val isPaid: Boolean get() = planned > 0.0 && remaining == 0.0
}

object FixedCostCalculator {

    /**
     * This month's loan payments, then payments made in this period for another month (a late or
     * early one): that money left this salary too.
     */
    fun loans(monthItems: List<MonthlyLoanItem>, paidInPeriod: List<PaidLoanInfo>): List<FixedCost> {
        val current = monthItems.map { item ->
            val amount = item.payment.amount
            FixedCost(
                kind = FixedCostKind.LOAN,
                id = item.payment.id,
                name = item.loanConfig.name,
                planned = amount,
                paid = if (item.payment.isPaid) amount else 0.0
            )
        }
        val currentIds = current.map { it.id }.toSet()
        val others = paidInPeriod.filterNot { it.paymentId in currentIds }.map {
            FixedCost(FixedCostKind.LOAN, it.paymentId, it.loanName, planned = it.amount, paid = it.amount)
        }
        return (current + others).sortedByDescending { it.planned }
    }

    /**
     * Recurring expenses of the period: what was paid plus every occurrence still due by
     * [periodEnd]. Paying moves the due date on, so the two never count the same occurrence.
     */
    fun recurring(
        active: List<RecurringTransaction>,
        periodTransactions: List<Transaction>,
        periodEnd: Date
    ): List<FixedCost> {
        val paid = periodTransactions
            .filter { it.type == TransactionType.EXPENSE && it.recurringId != null }
            .groupBy { it.recurringId ?: 0L }
        val items = active.filter { it.isActive && it.type == TransactionType.EXPENSE }.associateBy { it.id }
        return (items.keys + paid.keys).mapNotNull { id ->
            val item = items[id]
            val payments = paid[id].orEmpty()
            val paidAmount = payments.sumOf { it.amount }
            val due = item?.let { it.dueOccurrences(periodEnd).size * it.amount } ?: 0.0
            if (paidAmount + due <= 0.0) return@mapNotNull null
            FixedCost(
                kind = FixedCostKind.RECURRING,
                id = id,
                name = item?.description ?: payments.first().description,
                planned = paidAmount + due,
                paid = paidAmount
            )
        }.sortedByDescending { it.planned }
    }
}
