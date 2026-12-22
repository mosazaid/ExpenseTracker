package com.mousa.mizani

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.Category
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.domain.calculator.CategoryBudgetProgress
import com.mousa.mizani.presentation.feature.overview.components.PlanAndBudgetsCard
import com.mousa.mizani.presentation.feature.statistics.components.CategoryRow
import com.mousa.mizani.presentation.feature.overview.components.FinancialHealthScoreCard
import com.mousa.mizani.presentation.feature.overview.components.FinancialInsightsCard
import com.mousa.mizani.presentation.common.TransactionDetailBottomSheet
import com.mousa.mizani.presentation.theme.MizaniTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Date

@RunWith(AndroidJUnit4::class)
class NewFeaturesUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun testCategoryRow_rendersWithoutBudget() {
        val category = Category(
            id = 1L,
            name = "Groceries",
            icon = "ShoppingCart",
            color = "#4CAF50",
            type = TransactionType.EXPENSE,
            isDefault = true
        )

        composeTestRule.setContent {
            MizaniTheme {
                CategoryRow(
                    category = category,
                    budgetProgress = null,
                    onEdit = {},
                    onDelete = {},
                    onSetBudget = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Groceries").assertIsDisplayed()
        composeTestRule.onNodeWithText("+ Set Budget").assertIsDisplayed()
    }

    @Test
    fun testCategoryRow_rendersWithBudget() {
        val category = Category(
            id = 2L,
            name = "Entertainment",
            icon = "Movie",
            color = "#9C27B0",
            type = TransactionType.EXPENSE,
            isDefault = false
        )
        val progress = CategoryBudgetProgress(
            categoryId = 2L,
            limit = 500.0,
            spent = 250.0
        )

        composeTestRule.setContent {
            MizaniTheme {
                CategoryRow(
                    category = category,
                    budgetProgress = progress,
                    onEdit = {},
                    onDelete = {},
                    onSetBudget = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Entertainment").assertIsDisplayed()
        composeTestRule.onNodeWithText("Monthly Budget").assertIsDisplayed()
        composeTestRule.onNodeWithText("50%").assertIsDisplayed()
    }

    private val dining = Category(
        id = 5L,
        name = "Dining Out",
        icon = "Restaurant",
        color = "#FF9800",
        type = TransactionType.EXPENSE
    )

    private fun showPlanAndBudgets(budgets: List<CategoryBudgetProgress>) {
        composeTestRule.setContent {
            MizaniTheme {
                PlanAndBudgetsCard(
                    plan = null,
                    budgets = budgets,
                    categoryMap = mapOf(5L to dining, 6L to dining.copy(id = 6L, name = "Groceries")),
                    onOpenPlan = {},
                    onOpenBudgets = {}
                )
            }
        }
    }

    @Test
    fun testPlanAndBudgetsCard_offersABudgetWhenThereIsNone() {
        showPlanAndBudgets(emptyList())

        composeTestRule.onNodeWithText("Plan and budgets").assertIsDisplayed()
        composeTestRule.onNodeWithText("Set a category budget").assertIsDisplayed()
    }

    @Test
    fun testPlanAndBudgetsCard_hidesViewAllForASingleBudget() {
        showPlanAndBudgets(listOf(CategoryBudgetProgress(categoryId = 5L, limit = 200.0, spent = 160.0)))

        composeTestRule.onNodeWithText("Dining Out", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("View all budgets", substring = true).assertDoesNotExist()
    }

    @Test
    fun testPlanAndBudgetsCard_showsTheBudgetClosestToItsLimitAndViewAll() {
        showPlanAndBudgets(
            listOf(
                CategoryBudgetProgress(categoryId = 6L, limit = 200.0, spent = 20.0),
                CategoryBudgetProgress(categoryId = 5L, limit = 200.0, spent = 160.0)
            )
        )

        composeTestRule.onNodeWithText("Dining Out", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Groceries", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("View all budgets (2)").assertIsDisplayed()
    }

    @Test
    fun testFinancialInsightsCard_rendersOnTrack() {
        composeTestRule.setContent {
            MizaniTheme {
                FinancialInsightsCard(
                    totalIncome = 3000.0,
                    totalExpense = 800.0,
                    totalWallet = 0.0
                )
            }
        }

        composeTestRule.onNodeWithText("AI Spending Insights").assertIsDisplayed()
        composeTestRule.onNodeWithText("ON TRACK").assertIsDisplayed()
    }

    @Test
    fun testFinancialHealthScoreCard_rendersScoreCard() {
        composeTestRule.setContent {
            MizaniTheme {
                FinancialHealthScoreCard(
                    totalIncome = 5000.0,
                    totalExpense = 1500.0,
                    budgetAdherenceRatio = 0.9f,
                    activeLoansUnpaidCount = 0
                )
            }
        }

        composeTestRule.onNodeWithText("Financial Health Score").assertIsDisplayed()
        composeTestRule.onNodeWithText("Financial Master").assertIsDisplayed()
    }

    @Test
    fun testTransactionDetailBottomSheet_rendersTransactionDetails() {
        val transaction = Transaction(
            id = 101L,
            amount = 45.50,
            description = "Evening treats",
            date = Date(),
            type = TransactionType.EXPENSE,
            categoryId = 1L,
            accountType = AccountType.WALLET
        )
        val category = Category(
            id = 1L,
            name = "Snacks & Sweets",
            icon = "Restaurant",
            color = "#FF5722",
            type = TransactionType.EXPENSE
        )

        composeTestRule.setContent {
            MizaniTheme {
                TransactionDetailBottomSheet(
                    onReadPrices = {},
                    transaction = transaction,
                    category = category,
                    splits = emptyList(),
                    onDismissRequest = {},
                    onEdit = {},
                    onDelete = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Transaction Details").assertIsDisplayed()
        composeTestRule.onNodeWithText("Snacks & Sweets").assertIsDisplayed()
        composeTestRule.onNodeWithText("Evening treats").assertIsDisplayed()
    }
}
