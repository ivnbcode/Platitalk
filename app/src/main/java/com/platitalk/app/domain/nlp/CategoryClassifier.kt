package com.platitalk.app.domain.nlp

import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.TransactionType

/**
 * Extensible offline category classifier that combines a deterministic Spanish dictionary
 * with dynamic learning from existing Room categories and transaction history (including emoji categories).
 */
object CategoryClassifier {

    private val defaultExpenseRules: List<Pair<String, List<String>>> = listOf(
        "Suscripciones" to listOf(
            "suscripcion", "netflix", "spotify", "torbox", "youtube", "disney", "hbo", "max",
            "amazon prime", "prime video", "icloud", "chatgpt", "openai", "claude", "apple music",
            "xbox", "playstation", "membresia", "mensualidad", "plan mensual", "patreon", "crunchyroll"
        ),
        "Transporte" to listOf(
            "transporte", "gasolina", "tanqueo", "bus", "buseta", "metro", "transmilenio", "sitp",
            "mio", "uber", "didi", "indriver", "taxi", "cabify", "peaje", "parqueadero", "estacionamiento",
            "pasaje", "pasajes", "moto", "taller", "aceite", "llanta", "soat", "vuelo", "tiquete"
        ),
        "Comida" to listOf(
            "almuerzo", "desayuno", "cena", "comida", "restaurante", "hamburguesa", "pizza",
            "pollo", "empanada", "arepa", "corrientazo", "menu", "domicilio", "rappi", "sushi",
            "tacos", "perro caliente", "helado", "postre", "snack", "mecato", "galletas",
            "jugo", "gaseosa", "agua", "cerveza", "bar", "panaderia", "pan", "tinto", "cafe", "cafeteria"
        ),
        "Mercado" to listOf(
            "mercado", "supermercado", "d1", "ara", "exito", "jumbo", "carulla", "olimpica",
            "tienda", "frutas", "verduras", "carne", "leche", "huevos", "arroz", "despensa", "abarrotes"
        ),
        "Servicios" to listOf(
            "servicios", "luz", "energia", "agua", "acueducto", "gas", "internet", "wifi", "celular",
            "plan de datos", "recarga", "telefono", "factura", "administracion", "arriendo", "alquiler"
        ),
        "Salud" to listOf(
            "salud", "farmacia", "drogueria", "medicina", "medicamento", "pastillas", "medico",
            "doctor", "consulta", "odontologo", "dentista", "eps", "examen", "laboratorio", "gym", "gimnasio"
        ),
        "Hogar" to listOf(
            "hogar", "casa", "aseo", "limpieza", "detergente", "jabon", "mueble", "ferreteria",
            "bombillo", "reparacion", "decoracion", "cocina", "mascota", "perro", "gato", "veterinario"
        ),
        "Entretenimiento" to listOf(
            "cine", "boleta", "concierto", "teatro", "juego", "videojuego", "steam", "fiesta",
            "salida", "viaje", "hotel", "paseo", "parque", "entretenimiento"
        ),
        "Educación" to listOf(
            "curso", "libro", "libros", "universidad", "colegio", "matricula", "cuaderno",
            "papeleria", "impresion", "fotocopia", "clases", "seminario", "educacion"
        ),
        "Ropa" to listOf(
            "ropa", "camisa", "camiseta", "pantalon", "jean", "zapatos", "tenis", "chaqueta",
            "medias", "vestido", "bolso", "lavanderia", "peluqueria", "barberia", "corte de pelo"
        )
    )

    private val defaultIncomeRules: List<Pair<String, List<String>>> = listOf(
        "Subsidios" to listOf("subsidio", "caja de compensacion", "compensar", "cafam", "colsubsidio", "comfama", "comfenalco", "ayuda"),
        "Salario" to listOf("salario", "sueldo", "nomina", "quincena", "pago mensual", "trabajo", "honorarios", "freelance", "prima", "bono"),
        "Ventas" to listOf("venta", "vendi", "cliente", "factura cobrada", "negocio", "comision"),
        "Reembolsos" to listOf("devolvieron", "devolucion", "reembolso", "vuelta", "cashback"),
        "Transferencias" to listOf("transferencia", "consignacion", "consignaron", "nequi", "daviplata", "regalo", "prestamo")
    )

    private val emojiRegex = Regex("[\\p{So}\\p{Cn}][\\uFE0E\\uFE0F]?(?:\\u200D[\\p{So}\\p{Cn}][\\uFE0E\\uFE0F]?)*")

    fun classify(
        rawSegment: String,
        cleanDescription: String,
        type: TransactionType,
        isRecurring: Boolean = false,
        history: List<Transaction> = emptyList(),
        existingCategories: List<String> = emptyList()
    ): String {
        // 1. If user explicitly included an emoji in the text (e.g., "Pan 🍞 4500"), use it as category
        val inlineEmoji = emojiRegex.find(rawSegment)?.value?.trim()
        if (!inlineEmoji.isNullOrEmpty()) {
            return inlineEmoji
        }

        val normalizedInput = AmountParser.stripAccents("$rawSegment $cleanDescription".lowercase())
        val inputTokens = tokenize(normalizedInput)

        // 2. Learn from user's own Room history first (e.g., "Pan" -> "🍞" if previously categorized that way)
        if (history.isNotEmpty() && inputTokens.isNotEmpty()) {
            val learned = learnFromHistory(inputTokens, normalizedInput, history)
            if (learned != null) return learned
        }

        // 3. Match against existing custom categories in Room by name
        for (cat in existingCategories) {
            val normCat = AmountParser.stripAccents(cat.lowercase().trim())
            if (normCat.length >= 3 && normalizedInput.contains(normCat)) {
                return cat
            }
        }

        // 4. Recurring phrases strongly indicate Suscripciones for expenses
        if (isRecurring && type == TransactionType.GASTO) {
            return "Suscripciones"
        }

        // 5. Built-in Spanish dictionary rules
        val rules = if (type == TransactionType.INGRESO) defaultIncomeRules else defaultExpenseRules
        for ((category, keywords) in rules) {
            for (kw in keywords) {
                val pattern = Regex("(?<![\\p{L}\\d])${Regex.escape(kw)}(?![\\p{L}\\d])")
                if (pattern.containsMatchIn(normalizedInput)) {
                    // Special affinity: if the user already has "🍞" in existingCategories and says "pan"/"panaderia"
                    if (kw in listOf("pan", "panaderia") && existingCategories.contains("🍞")) {
                        return "🍞"
                    }
                    return category
                }
            }
        }

        return if (type == TransactionType.INGRESO) "Ingresos" else "General"
    }

    private fun learnFromHistory(
        inputTokens: Set<String>,
        normalizedInput: String,
        history: List<Transaction>
    ): String? {
        var bestCategory: String? = null
        var bestScore = 0

        for (tx in history) {
            if (tx.category.isBlank()) continue
            val normDesc = AmountParser.stripAccents(tx.description.lowercase().trim())
            if (normDesc.isBlank()) continue

            // Exact substring match on a previous transaction description
            if (normDesc.length >= 3 && (normalizedInput.contains(normDesc) || normDesc == normalizedInput.trim())) {
                val score = normDesc.length * 10
                if (score > bestScore) {
                    bestScore = score
                    bestCategory = tx.category
                }
                continue
            }

            // Token overlap match (meaningful words >= 3 chars)
            val txTokens = tokenize(normDesc)
            val overlap = inputTokens.intersect(txTokens)
            if (overlap.isNotEmpty()) {
                val score = overlap.sumOf { it.length }
                if (score > bestScore) {
                    bestScore = score
                    bestCategory = tx.category
                }
            }
        }

        return if (bestScore >= 3) bestCategory else null
    }

    private fun tokenize(text: String): Set<String> {
        val stopWords = setOf(
            "de", "en", "el", "la", "los", "las", "un", "una", "por", "para", "con", "del",
            "hoy", "ayer", "antier", "anteayer", "gaste", "compre", "pague", "recibi", "mil", "pesos"
        )
        return Regex("[a-z]+")
            .findAll(text)
            .map { it.value }
            .filter { it.length >= 3 && it !in stopWords }
            .toSet()
    }
}
