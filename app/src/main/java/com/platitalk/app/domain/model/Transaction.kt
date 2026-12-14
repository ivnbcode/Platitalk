package com.platitalk.app.domain.model

enum class TransactionType(val csvLabel: String) {
    GASTO("Gasto"),
    INGRESO("Ingreso");

    companion object {
        fun fromCsv(value: String): TransactionType {
            val normalized = value.trim().lowercase()
            return if (normalized == "ingreso" || normalized == "income" || normalized == "entrada") {
                INGRESO
            } else {
                GASTO
            }
        }
    }
}

data class Transaction(
    val id: Long = 0,
    val date: String, // YYYY-MM-DD
    val time: String, // HH:mm
    val type: TransactionType,
    val description: String,
    val category: String,
    val amount: Long,
    val currency: String = "COP",
    val ignored: Boolean = false,
    val subscriptionId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

enum class TransactionFilter(val label: String) {
    ALL("Todos"),
    EXPENSES("Gastos"),
    INCOME("Ingresos"),
    IGNORED("Ignorados")
}
