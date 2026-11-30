package com.mousa.mizani.domain.calculator

import com.mousa.mizani.data.database.entities.SubCategory
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionSplit

/**
 * The subcategories no saved transaction or split refers to. Transactions keep a subcategory as
 * text in `subDescription`; splits keep its id, its name, or both. Names only count within the
 * subcategory's own category.
 */
fun unusedSubCategories(
    subCategories: List<SubCategory>,
    transactions: List<Transaction>,
    splits: List<TransactionSplit>
): List<SubCategory> {
    val categoryByTransaction = transactions.associate { it.id to it.categoryId }
    val usedIds = splits.mapNotNull { it.subCategoryId }.toSet()
    val usedNames = buildSet {
        transactions.forEach { add(it.categoryId to it.subDescription.asKey()) }
        splits.forEach { add(categoryByTransaction[it.transactionId] to it.subCategoryName.asKey()) }
    }
    return subCategories.filterNot { it.id in usedIds || (it.categoryId to it.name.asKey()) in usedNames }
}

private fun String?.asKey(): String = this?.trim()?.lowercase().orEmpty()
