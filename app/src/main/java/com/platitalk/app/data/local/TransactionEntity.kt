package com.platitalk.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.TransactionType

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["date", "time"]),
        Index(value = ["subscriptionId"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val time: String,
    val type: TransactionType,
    val description: String,
    val category: String,
    val amount: Long,
    val currency: String = "COP",
    val ignored: Boolean = false,
    val subscriptionId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

fun TransactionEntity.toDomain(): Transaction = Transaction(
    id = id,
    date = date,
    time = time,
    type = type,
    description = description,
    category = category,
    amount = amount,
    currency = currency,
    ignored = ignored,
    subscriptionId = subscriptionId,
    createdAt = createdAt
)

fun Transaction.toEntity(): TransactionEntity = TransactionEntity(
    id = id,
    date = date,
    time = time,
    type = type,
    description = description,
    category = category,
    amount = amount,
    currency = currency,
    ignored = ignored,
    subscriptionId = subscriptionId,
    createdAt = createdAt
)
