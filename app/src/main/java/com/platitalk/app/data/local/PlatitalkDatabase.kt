package com.platitalk.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.platitalk.app.domain.model.TransactionType

class PlatitalkTypeConverters {
    @TypeConverter
    fun fromTransactionType(type: TransactionType): String = type.name

    @TypeConverter
    fun toTransactionType(value: String): TransactionType =
        TransactionType.entries.firstOrNull { it.name == value } ?: TransactionType.GASTO
}

@Database(
    entities = [TransactionEntity::class, SubscriptionEntity::class],
    version = 1,
    exportSchema = true
)
@TypeConverters(PlatitalkTypeConverters::class)
abstract class PlatitalkDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun subscriptionDao(): SubscriptionDao

    companion object {
        const val DATABASE_NAME = "platitalk.db"
    }
}
