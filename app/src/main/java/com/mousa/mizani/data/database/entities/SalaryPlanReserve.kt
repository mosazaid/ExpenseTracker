package com.mousa.mizani.data.database.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.Date

/**
 * Money set aside for a subcategory in one salary period (ADR-003). A label on the user's money,
 * not a balance. [subCategoryName] is the stored (raw) name, the same text transactions keep.
 */
@Entity(
    tableName = "salary_plan_reserves",
    foreignKeys = [
        ForeignKey(
            entity = Category::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("categoryId"),
        Index(value = ["periodStart", "categoryId", "subCategoryName"], unique = true)
    ]
)
data class SalaryPlanReserve(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val periodStart: Date,
    val categoryId: Long,
    val subCategoryName: String,
    val amount: Double,
    val createdAt: Date = Date()
)
