package com.platitalk.app.domain.model

data class Subscription(
    val id: Long = 0,
    val description: String,
    val category: String = "Suscripciones",
    val amount: Long,
    val currency: String = "COP",
    val dayOfMonth: Int, // 1..31
    val billingTime: String = "09:00",
    val lastRegisteredMonth: String? = null, // YYYY-MM
    val active: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)
