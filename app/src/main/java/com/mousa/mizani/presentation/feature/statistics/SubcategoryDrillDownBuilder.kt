package com.mousa.mizani.presentation.feature.statistics

import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionSplit
import com.mousa.mizani.presentation.feature.statistics.model.DrillDownTransactionItem
import com.mousa.mizani.presentation.feature.statistics.model.SubcategoryPeriodDrillDown

/** Subcategory key used for rows and splits without a subcategory; shown through CategoryNames. */
private const val OTHER_SUBCATEGORY = "Other"

/**
 * The rows behind one subcategory for one period. A split transaction adds one row per matching
 * split, so each row gets its own [DrillDownTransactionItem.rowKey]: the transaction id alone
 * repeats when a transaction is split twice into the same subcategory.
 */
internal fun buildSubcategoryDrillDown(
    transactions: List<Transaction>,
    splitsByTxnId: Map<Long, List<TransactionSplit>>,
    categoryId: Long,
    categoryName: String,
    subcategoryName: String,
    periodLabel: String
): SubcategoryPeriodDrillDown {
    val rows = transactions
        .filter { it.categoryId == categoryId }
        .flatMap { txn ->
            val splits = splitsByTxnId[txn.id].orEmpty()
            if (splits.isEmpty()) {
                listOfNotNull(plainRow(txn, subcategoryName))
            } else {
                splits.filter { subcategoryOf(it.subCategoryName).equals(subcategoryName, ignoreCase = true) }
                    .map { splitRow(txn, it, categoryName) }
            }
        }
    return SubcategoryPeriodDrillDown(
        periodLabel = periodLabel,
        totalAmount = rows.sumOf { it.amount },
        transactionCount = rows.size,
        transactions = rows.sortedByDescending { it.date }
    )
}

private fun subcategoryOf(name: String?): String = name?.trim()?.takeIf { it.isNotBlank() } ?: OTHER_SUBCATEGORY

private fun plainRow(txn: Transaction, subcategoryName: String): DrillDownTransactionItem? {
    if (!subcategoryOf(txn.subDescription).equals(subcategoryName, ignoreCase = true)) return null
    return DrillDownTransactionItem(
        rowKey = "t${txn.id}",
        id = txn.id,
        title = txn.description.takeIf { it.isNotBlank() } ?: subcategoryName,
        note = txn.subDescription,
        amount = txn.amount,
        date = txn.date,
        accountType = txn.accountType,
        isSplit = false
    )
}

private fun splitRow(txn: Transaction, split: TransactionSplit, categoryName: String) = DrillDownTransactionItem(
    rowKey = "s${txn.id}_${split.id}",
    id = txn.id,
    title = split.note?.takeIf { it.isNotBlank() } ?: txn.description.takeIf { it.isNotBlank() } ?: categoryName,
    note = null, // split rows are labelled by the localized "Split" badge in the UI
    amount = split.amount,
    date = txn.date,
    accountType = txn.accountType,
    isSplit = true,
    parentAmount = txn.amount
)
