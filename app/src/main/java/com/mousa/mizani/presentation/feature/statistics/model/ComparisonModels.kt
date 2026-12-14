package com.mousa.mizani.presentation.feature.statistics.model

import com.mousa.mizani.domain.calculator.PeriodBounds
import com.mousa.mizani.data.database.entities.AccountType
import java.util.Date

enum class ComparisonMode(@androidx.annotation.StringRes val labelRes: Int) {
    DAY_NORMALIZED(com.mousa.mizani.R.string.stats_mode_same_days),
    FULL_PERIOD(com.mousa.mizani.R.string.stats_mode_full_period)
}

data class PeriodOption(
    val key: String,
    val label: String,
    val bounds: PeriodBounds,
    val isCurrent: Boolean = false
)

data class SubcategoryComparisonItem(
    val name: String,
    val baseAmount: Double,
    val compareAmount: Double,
    val deltaAmount: Double,
    val deltaPercent: Float?,
    val baseTxnCount: Int,
    val varianceInsight: SpikeInsight? = null
)

data class CategoryComparisonItem(
    val categoryId: Long,
    val categoryName: String,
    val categoryIcon: String,
    val categoryColor: String,
    val baseTotal: Double,
    val compareTotal: Double,
    val deltaAmount: Double,
    val deltaPercent: Float?,
    val subcategories: List<SubcategoryComparisonItem>,
    val topSpikeInsight: SpikeDriver? = null
)

data class DrillDownTransactionItem(
    /** Unique per row: one transaction can show several split rows in the same subcategory. */
    val rowKey: String,
    val id: Long,
    val title: String,
    val note: String?,
    val amount: Double,
    val date: Date,
    val accountType: AccountType,
    val isSplit: Boolean,
    val parentAmount: Double? = null
)

data class SubcategoryPeriodDrillDown(
    val periodLabel: String,
    val totalAmount: Double,
    val transactionCount: Int,
    val transactions: List<DrillDownTransactionItem>
)

data class SubcategoryDrillDownData(
    val categoryId: Long,
    val categoryName: String,
    val categoryIcon: String,
    val subcategoryName: String,
    val basePeriod: SubcategoryPeriodDrillDown,
    val comparePeriod: SubcategoryPeriodDrillDown? = null,
    val initialPeriodIndex: Int = 0
) {
    // Backwards-compatible accessors targeting basePeriod
    val periodLabel: String get() = basePeriod.periodLabel
    val totalAmount: Double get() = basePeriod.totalAmount
    val transactionCount: Int get() = basePeriod.transactionCount
    val transactions: List<DrillDownTransactionItem> get() = basePeriod.transactions
}

data class AdvancedComparisonData(
    val basePeriod: PeriodBounds,
    val comparePeriod: PeriodBounds,
    val mode: ComparisonMode,
    val cutoffDay: Int?,
    val baseTotalExpense: Double,
    val compareTotalExpense: Double,
    val overallDeltaPercent: Float?,
    val categories: List<CategoryComparisonItem>,
    val availablePeriods: List<PeriodOption> = emptyList()
)


/** A subcategory that rose sharply. The UI turns it into a sentence in the app language. */
data class SpikeInsight(
    val percent: Int,
    val purchaseCount: Int,
    val topDescription: String? = null,
    val topAmount: Double? = null
)

/** The subcategory that drove a category's rise; [subcategoryName] is the stored (English) name. */
data class SpikeDriver(
    val subcategoryName: String,
    val percent: Int
)
