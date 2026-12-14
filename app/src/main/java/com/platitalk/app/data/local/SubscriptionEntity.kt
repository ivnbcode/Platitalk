package com.platitalk.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.platitalk.app.domain.model.Subscription

@Entity(tableName = "subscriptions")
data class SubscriptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val description: String,
    val category: String = "Suscripciones",
    val amount: Long,
    val currency: String = "COP",
    val dayOfMonth: Int,
    val billingTime: String = "09:00",
    val lastRegisteredMonth: String? = null,
    val active: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

fun SubscriptionEntity.toDomain(): Subscription = Subscription(
    id = id,
    description = description,
    category = category,
    amount = amount,
    currency = currency,
    dayOfMonth = dayOfMonth,
    billingTime = billingTime,
    lastRegisteredMonth = lastRegisteredMonth,
    active = active,
    createdAt = createdAt
)

fun Subscription.toEntity(): SubscriptionEntity = SubscriptionEntity(
    id = id,
    description = description,
    category = category,
    amount = amount,
    currency = currency,
    dayOfMonth = dayOfMonth,
    billingTime = billingTime,
    lastRegisteredMonth = lastRegisteredMonth,
    active = active,
    createdAt = createdAt
)
