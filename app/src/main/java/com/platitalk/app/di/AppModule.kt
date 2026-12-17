package com.platitalk.app.di

import android.content.Context
import androidx.room.Room
import com.platitalk.app.data.local.BudgetOverrideDao
import com.platitalk.app.data.local.PlatitalkDatabase
import com.platitalk.app.data.local.SubscriptionDao
import com.platitalk.app.data.local.TransactionDao
import com.platitalk.app.data.repository.BudgetRepositoryImpl
import com.platitalk.app.data.repository.SubscriptionRepositoryImpl
import com.platitalk.app.data.repository.TransactionRepositoryImpl
import com.platitalk.app.domain.repository.BudgetRepository
import com.platitalk.app.domain.repository.SubscriptionRepository
import com.platitalk.app.domain.repository.TransactionRepository
import dagger.Binds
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
    fun provideDatabase(@ApplicationContext context: Context): PlatitalkDatabase =
        Room.databaseBuilder(
            context,
            PlatitalkDatabase::class.java,
            PlatitalkDatabase.DATABASE_NAME
        )
            .addMigrations(PlatitalkDatabase.MIGRATION_1_2)
            .build()

    @Provides
    fun provideTransactionDao(db: PlatitalkDatabase): TransactionDao = db.transactionDao()

    @Provides
    fun provideSubscriptionDao(db: PlatitalkDatabase): SubscriptionDao = db.subscriptionDao()

    @Provides
    fun provideBudgetOverrideDao(db: PlatitalkDatabase): BudgetOverrideDao = db.budgetOverrideDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindTransactionRepository(impl: TransactionRepositoryImpl): TransactionRepository

    @Binds
    @Singleton
    abstract fun bindSubscriptionRepository(impl: SubscriptionRepositoryImpl): SubscriptionRepository

    @Binds
    @Singleton
    abstract fun bindBudgetRepository(impl: BudgetRepositoryImpl): BudgetRepository
}
