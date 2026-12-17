package com.platitalk.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.platitalk.app.domain.model.TransactionType

class PlatitalkTypeConverters {
    @TypeConverter
    fun fromTransactionType(type: TransactionType): String = type.name

    @TypeConverter
    fun toTransactionType(value: String): TransactionType =
        TransactionType.entries.firstOrNull { it.name == value } ?: TransactionType.GASTO
}

@Database(
    entities = [
        TransactionEntity::class,
        SubscriptionEntity::class,
        BudgetOverrideEntity::class
    ],
    version = 2,
    exportSchema = true
)
@TypeConverters(PlatitalkTypeConverters::class)
abstract class PlatitalkDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun subscriptionDao(): SubscriptionDao
    abstract fun budgetOverrideDao(): BudgetOverrideDao

    companion object {
        const val DATABASE_NAME = "platitalk.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `budget_overrides` (
                        `category_key` TEXT NOT NULL,
                        `custom_limit_amount` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        PRIMARY KEY(`category_key`)
                    )
                    """.trimIndent()
                )
            }
        }
    }
}
