package com.platitalk.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "budget_overrides")
data class BudgetOverrideEntity(
    @PrimaryKey
    @ColumnInfo(name = "category_key")
    val categoryKey: String,

    @ColumnInfo(name = "custom_limit_amount")
    val customLimitAmount: Long,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis()
)
