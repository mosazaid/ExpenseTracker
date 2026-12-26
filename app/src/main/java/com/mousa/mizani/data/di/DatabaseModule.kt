package com.mousa.mizani.data.di

import android.content.Context
import com.mousa.mizani.data.database.AppDatabase
import com.mousa.mizani.data.database.dao.AppAlertDao
import com.mousa.mizani.data.database.dao.BudgetDao
import com.mousa.mizani.data.database.dao.CategoryDao
import com.mousa.mizani.data.database.dao.ConfiguredLoanDao
import com.mousa.mizani.data.database.dao.MonthlyLoanPaymentDao
import com.mousa.mizani.data.database.dao.RecurringTransactionDao
import com.mousa.mizani.data.database.dao.SubCategoryDao
import com.mousa.mizani.data.database.dao.TransactionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase {
        return AppDatabase.getDatabase(context)
    }

    @Provides
    fun provideTransactionDao(database: AppDatabase): TransactionDao {
        return database.transactionDao()
    }

    @Provides
    fun provideCategoryDao(database: AppDatabase): CategoryDao {
        return database.categoryDao()
    }

    @Provides
    fun provideSalaryPlanDao(database: AppDatabase): com.mousa.mizani.data.database.dao.SalaryPlanDao =
        database.salaryPlanDao()

    @Provides
    fun provideBudgetDao(database: AppDatabase): BudgetDao {
        return database.budgetDao()
    }

    @Provides
    fun provideRecurringTransactionDao(database: AppDatabase): RecurringTransactionDao {
        return database.recurringTransactionDao()
    }

    @Provides
    fun provideSubCategoryDao(database: AppDatabase): SubCategoryDao {
        return database.subCategoryDao()
    }

    @Provides
    fun provideConfiguredLoanDao(database: AppDatabase): ConfiguredLoanDao {
        return database.configuredLoanDao()
    }

    @Provides
    fun provideMonthlyLoanPaymentDao(database: AppDatabase): MonthlyLoanPaymentDao {
        return database.monthlyLoanPaymentDao()
    }

    @Provides
    fun provideAppAlertDao(database: AppDatabase): AppAlertDao {
        return database.appAlertDao()
    }

    @Provides
    fun provideTransactionSplitDao(database: AppDatabase): com.mousa.mizani.data.database.dao.TransactionSplitDao {
        return database.transactionSplitDao()
    }

    @Provides
    fun provideCurrencyExchangeDao(database: AppDatabase): com.mousa.mizani.data.database.dao.CurrencyExchangeDao {
        return database.currencyExchangeDao()
    }

    @Provides
    fun provideTripDao(database: AppDatabase): com.mousa.mizani.data.database.dao.TripDao {
        return database.tripDao()
    }

    @Provides
    fun provideItemPriceHistoryDao(database: AppDatabase): com.mousa.mizani.data.database.dao.ItemPriceHistoryDao {
        return database.itemPriceHistoryDao()
    }

    @Provides
    fun providePendingSmsTransactionDao(database: AppDatabase): com.mousa.mizani.data.database.dao.PendingSmsTransactionDao {
        return database.pendingSmsTransactionDao()
    }
}