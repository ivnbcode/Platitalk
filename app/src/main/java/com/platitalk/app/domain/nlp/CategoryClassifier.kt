package com.platitalk.app.domain.nlp

import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.TransactionType

/**
 * Hybrid offline category classifier (< 2 ms latency, 0 MB ML binary overhead):
 * 1. Explicit inline emoji ("Pan 🍞 4500" -> "🍞")
 * 2. Weighted Naive Bayes / recency-boosted voting over user's Room history
 *    using exact matches, Spanish stems, and character-trigram fuzzy similarity
 * 3. Match against existing custom categories in Room
 * 4. Expanded Colombian / Latin American Spanish lexicon (350+ terms) with
 *    Spanish stemming and typo-tolerant trigram matching for SpeechRecognizer errors
 */
object CategoryClassifier {

    private val defaultExpenseRules: List<Pair<String, List<String>>> = listOf(
        "Suscripciones" to listOf(
            "suscripcion", "netflix", "spotify", "torbox", "youtube", "disney", "hbo", "max",
            "amazon prime", "prime video", "icloud", "google one", "chatgpt", "openai", "claude",
            "gemini", "apple music", "xbox", "playstation", "membresia", "mensualidad",
            "plan mensual", "patreon", "crunchyroll", "canva", "notion", "figma", "github",
            "vpn", "real debrid", "debrid", "twitch", "paramount", "vix", "deezer", "tidal",
            "audible", "kindle", "office 365", "microsoft 365", "dropbox"
        ),
        "Transporte" to listOf(
            "transporte", "gasolina", "gasolinera", "tanqueo", "tanquear", "combustible", "acpm",
            "bus", "buseta", "colectivo", "metro", "transmilenio", "sitp", "mio", "megabus",
            "transcaribe", "transmetro", "metrolinea", "uber", "didi", "indriver", "indrive",
            "taxi", "mototaxi", "moto taxi", "bicitaxi", "carrera", "carrerita", "cabify", "yango",
            "peaje", "parqueadero", "estacionamiento", "pasaje", "moto", "carro", "vehiculo",
            "taller", "mecanico", "aceite", "llanta", "pinchazo", "lavadero", "soat",
            "tecnomecanica", "vuelo", "tiquete", "terminal", "bicicleta", "bicicleteria"
        ),
        "Comida" to listOf(
            "almuerzo", "desayuno", "cena", "comida", "restaurante", "hamburguesa", "pizza",
            "pollo", "asadero", "empanada", "arepa", "arepa de huevo", "bunuelo", "pandebono", "almojabana",
            "croissant", "torta", "pastel", "corrientazo", "menu", "ejecutivo", "domicilio",
            "rappi", "ifood", "uber eats", "sushi", "tacos", "perro caliente", "salchipapa",
            "salchicha", "salchichon", "chorizo", "chicharron", "bandeja", "sancocho", "ajiaco",
            "tamal", "patacon", "pataconada", "picada", "helado", "postre", "snack", "mecato", "chocorramo",
            "galleta", "papas", "jugo", "gaseosa", "agua", "cerveza", "pola", "fria", "frias",
            "trago", "licor", "bar", "estadero", "panaderia", "pan", "tinto", "cafe", "cafeteria",
            "juan valdez", "tostao", "oma", "starbucks", "dunkin", "frisby", "crepes", "corral",
            "kfc", "mcdonalds", "wok", "chuzo", "chuzo desgranado", "desgranado", "mazorcada",
            "sanduche", "sandwich", "ensalada", "sopa", "chocolate",
            "butifarra", "carimanola", "bollo", "bollo limpio", "bollo de yuca", "bollo de mazorca",
            "suero", "dedito", "kibbe", "quibe", "frito", "cayeye", "mote de queso", "mojarra",
            "arroz de lisa", "raspao", "corozo", "boli"
        ),
        "Mercado" to listOf(
            "mercado", "supermercado", "mercar", "d1", "ara", "isimo", "exito", "jumbo",
            "carulla", "olimpica", "alkosto", "makro", "pricesmart", "fruver", "surtifruver",
            "plaza", "tienda", "verduleria", "carniceria", "pescaderia", "fruta", "verdura",
            "carne", "res", "cerdo", "pechuga", "pescado", "atun", "leche", "queso", "queso costeno",
            "mantequilla", "yogurt", "huevo", "arroz", "pasta", "frijol", "lenteja", "yuca",
            "azucar", "harina", "despensa", "abarrote", "vivere", "granero", "tomate",
            "cebolla", "papa", "platano", "aguacate", "banano", "manzana", "melon", "patilla"
        ),
        "Servicios" to listOf(
            "servicio", "luz", "energia", "electricidad", "enel", "codensa", "epm", "afinia",
            "air-e", "aire", "triple a", "acueducto", "gas natural", "gases del caribe", "vanti", "surtigas",
            "internet", "wifi", "fibra", "celular", "claro", "movistar", "tigo", "wom", "etb",
            "plan de datos", "recarga", "paquete", "telefono", "factura", "recibo", "administracion",
            "arriendo", "alquiler", "canon", "hipoteca", "predial"
        ),
        "Salud" to listOf(
            "salud", "farmacia", "drogueria", "cruz verde", "farmatodo", "la rebaja", "locatel",
            "medicina", "medicamento", "remedio", "pastilla", "jarabe", "vitamina", "suplemento",
            "proteina", "medico", "doctor", "consulta", "copago", "cuota moderadora",
            "odontologo", "dentista", "ortodoncia", "optica", "gafa", "lente", "eps",
            "prepagada", "examen", "laboratorio", "terapia", "psicologo", "gym", "gimnasio",
            "smartfit", "bodytech", "entrenamiento"
        ),
        "Hogar" to listOf(
            "hogar", "casa", "apartamento", "aseo", "limpieza", "detergente", "jabon",
            "suavizante", "cloro", "limpido", "desinfectante", "papel higienico", "servilleta",
            "escoba", "trapero", "mueble", "colchon", "sabana", "toalla", "ferreteria",
            "homecenter", "bombillo", "reparacion", "plomero", "electricista", "decoracion",
            "cocina", "olla", "licuadora", "electrodomestico", "mascota", "perro", "gato",
            "veterinario", "concentrado", "arena"
        ),
        "Tecnología" to listOf(
            "tecnologia", "computador", "portatil", "laptop", "audifono", "cargador", "cable",
            "memoria", "disco", "ssd", "teclado", "mouse", "monitor", "impresora", "repuesto",
            "pantalla", "funda", "vidrio templado", "electronica", "amazon", "mercadolibre",
            "aliexpress", "temu"
        ),
        "Entretenimiento" to listOf(
            "cine", "cinecolombia", "procinal", "boleta", "entrada", "concierto", "teatro",
            "museo", "juego", "videojuego", "steam", "nintendo", "fiesta", "rumba", "discoteca",
            "salida", "viaje", "hotel", "airbnb", "paseo", "parque", "piscina", "bolos",
            "billar", "futbol", "cancha", "entretenimiento", "recocha", "pico", "verbena",
            "playa", "carnaval", "caseta", "chance", "baloto", "rifa"
        ),
        "Educación" to listOf(
            "curso", "udemy", "platzi", "coursera", "libro", "libreria", "universidad",
            "colegio", "matricula", "semestre", "cuaderno", "papeleria", "panamericana",
            "impresion", "fotocopia", "clase", "profesor", "tutoria", "seminario",
            "diplomado", "educacion"
        ),
        "Ropa" to listOf(
            "ropa", "camisa", "camiseta", "pantalon", "jean", "zapato", "tenis", "zapatilla",
            "chaqueta", "buso", "saco", "media", "vestido", "bolso", "morral", "reloj",
            "lavanderia", "tintoreria", "peluqueria", "barberia", "barbero", "corte de pelo",
            "manicure", "pedicure", "salon", "belleza", "shampoo", "champu", "crema",
            "perfume", "bloqueador", "desodorante", "maquillaje", "skincare", "shein"
        ),
        "Finanzas" to listOf(
            "cuota", "tarjeta", "credito", "banco", "interes", "deuda", "seguro", "poliza",
            "impuesto", "declaracion", "ahorro", "inversion", "cdt", "fiducia",
            "pagadiario", "gota a gota", "fiado"
        ),
        "Regalos" to listOf(
            "regalo", "detalle", "flor", "cumpleanos", "donacion", "propina", "aporte", "vaca", "liga"
        )
    )

    private val defaultIncomeRules: List<Pair<String, List<String>>> = listOf(
        "Subsidios" to listOf(
            "subsidio", "caja de compensacion", "compensar", "cafam", "colsubsidio",
            "comfama", "comfenalco", "ayuda", "auxilio"
        ),
        "Salario" to listOf(
            "salario", "sueldo", "nomina", "quincena", "pago mensual", "trabajo", "camello",
            "prima", "bono", "liquidacion", "cesantia", "vacacion"
        ),
        "Honorarios" to listOf(
            "honorario", "freelance", "proyecto", "consultoria", "asesoria", "servicio prestado",
            "rebusque", "rebusco"
        ),
        "Ventas" to listOf(
            "venta", "vendi", "cliente", "factura cobrada", "negocio", "comision", "pedido"
        ),
        "Reembolsos" to listOf(
            "devolvieron", "devolucion", "reembolso", "vuelta", "cashback", "saldo a favor"
        ),
        "Inversiones" to listOf(
            "rendimiento", "dividendo", "interes ganado", "ganancia", "cripto", "cdt", "accion"
        ),
        "Transferencias" to listOf(
            "transferencia", "consignacion", "consignaron", "nequi", "daviplata",
            "bancolombia", "nu", "regalo", "prestamo", "liga", "giro", "giraron", "pasaron"
        )
    )

    private val emojiRegex = Regex("[\\p{So}\\p{Cn}][\\uFE0E\\uFE0F]?(?:\\u200D[\\p{So}\\p{Cn}][\\uFE0E\\uFE0F]?)*")

    private val stopWords = setOf(
        "de", "del", "en", "el", "la", "los", "las", "un", "una", "unos", "unas",
        "por", "para", "pa", "pal", "con", "sin", "al", "lo", "su", "mi", "mis", "ese", "esa",
        "hoy", "ayer", "antier", "anteayer", "gaste", "compre", "pague", "recibi",
        "mil", "millon", "millones", "pesos", "cop", "palo", "palos", "palito", "palitos",
        "luca", "lucas", "luka", "lukas", "luquita", "luquitas",
        "barra", "barras", "barrita", "barritas", "quina", "quinas", "gamba", "gambas",
        "cincuenton", "billete", "billetes", "plata", "platirri", "billullo", "biyuyo", "marmaja", "pesares"
    )

    // Precompute stemmed lexicon once (zero per-call overhead)
    private data class CompiledRule(
        val category: String,
        val phraseKeywords: List<String>,
        val singleKeywords: List<String>,
        val stemmedKeywords: Set<String>
    )

    private val compiledExpenseRules: List<CompiledRule> by lazy { compileRules(defaultExpenseRules) }
    private val compiledIncomeRules: List<CompiledRule> by lazy { compileRules(defaultIncomeRules) }

    private fun compileRules(rules: List<Pair<String, List<String>>>): List<CompiledRule> =
        rules.map { (cat, kws) ->
            val phrases = kws.filter { it.contains(' ') }
            val singles = kws.filterNot { it.contains(' ') }
            val stems = singles.map { spanishStem(it) }.toSet()
            CompiledRule(cat, phrases, singles, stems)
        }

    fun classify(
        rawSegment: String,
        cleanDescription: String,
        type: TransactionType,
        isRecurring: Boolean = false,
        history: List<Transaction> = emptyList(),
        existingCategories: List<String> = emptyList()
    ): String {
        // 1. Explicit inline emoji ("Pan 🍞 4500")
        val inlineEmoji = emojiRegex.find(rawSegment)?.value?.trim()
        if (!inlineEmoji.isNullOrEmpty()) {
            return inlineEmoji
        }

        val normalizedDesc = AmountParser.stripAccents(cleanDescription.lowercase()).trim()
        val normalizedInput = AmountParser.stripAccents("$rawSegment $cleanDescription".lowercase()).trim()
        val inputTokens = tokenize(normalizedDesc.ifBlank { normalizedInput })
        val inputStems = inputTokens.map { spanishStem(it) }.toSet()

        // 2. Weighted Naive Bayes / recency-boosted voting over user's Room history
        //    Learns custom categories (including emojis like "🍞") and personal habits!
        if (history.isNotEmpty() && (inputTokens.isNotEmpty() || normalizedDesc.length >= 2)) {
            val learned = learnFromHistoryWeighted(
                normalizedDesc = normalizedDesc,
                normalizedInput = normalizedInput,
                inputTokens = inputTokens,
                inputStems = inputStems,
                type = type,
                history = history
            )
            if (learned != null) return learned
        }

        // 3. Direct match against existing custom category names in Room
        for (cat in existingCategories) {
            val normCat = AmountParser.stripAccents(cat.lowercase().trim())
            if (normCat.length >= 3) {
                val catStem = spanishStem(normCat)
                if (normalizedInput.contains(normCat) || catStem in inputStems) {
                    return cat
                }
            }
        }

        // 4. Recurring phrases strongly indicate Suscripciones for expenses
        if (isRecurring && type == TransactionType.GASTO) {
            return "Suscripciones"
        }

        // 5. Scored hybrid lexicon match (exact phrase > exact token > Spanish stem > fuzzy trigram)
        val rules = if (type == TransactionType.INGRESO) compiledIncomeRules else compiledExpenseRules
        var bestCategory: String? = null
        var bestScore = 0.0

        for (rule in rules) {
            var score = 0.0

            // Multi-word phrases (strongest signal, e.g. "caja de compensacion", "perro caliente", "cruz verde")
            for (phrase in rule.phraseKeywords) {
                if (normalizedInput.contains(phrase)) {
                    score += 12.0 + phrase.length * 0.2
                }
            }

            // Exact & stemmed token matching
            for (token in inputTokens) {
                val stem = spanishStem(token)
                when {
                    token in rule.singleKeywords -> score += 10.0
                    stem in rule.stemmedKeywords -> score += 8.0
                    token.length >= 5 -> {
                        // Typo / STT phonetic error tolerance (e.g. "farmasia" -> "farmacia", "deterjente" -> "detergente")
                        val bestSim = rule.singleKeywords
                            .filter { it.length >= 5 }
                            .maxOfOrNull { fuzzyTokenSimilarity(token, it) } ?: 0.0
                        if (bestSim >= 0.78) {
                            score += bestSim * 7.5
                        }
                    }
                }
            }

            if (score > bestScore) {
                bestScore = score
                bestCategory = rule.category
            }
        }

        if (bestCategory != null && bestScore >= 4.2) {
            // Special affinity: if user already uses "🍞" and mentions pan/panaderia
            if (bestCategory == "Comida" &&
                existingCategories.contains("🍞") &&
                (inputTokens.any { it == "pan" || it.startsWith("panad") })
            ) {
                return "🍞"
            }
            return bestCategory
        }

        return if (type == TransactionType.INGRESO) "Ingresos" else "General"
    }

    /**
     * Weighted Naive Bayes-style classifier trained on-the-fly from the user's own Room history.
     * Aggregates votes across all matching past entries (not just a single entry), giving higher
     * weight to exact description matches, Spanish stem matches, fuzzy similarity, and recency.
     */
    private fun learnFromHistoryWeighted(
        normalizedDesc: String,
        normalizedInput: String,
        inputTokens: Set<String>,
        inputStems: Set<String>,
        type: TransactionType,
        history: List<Transaction>
    ): String? {
        val categoryScores = mutableMapOf<String, Double>()
        val totalCount = history.size.coerceAtLeast(1)

        history.forEachIndexed { index, tx ->
            if (tx.category.isBlank()) return@forEachIndexed
            // Slightly prefer same transaction type (GASTO vs INGRESO)
            val typeMultiplier = if (tx.type == type) 1.0 else 0.4
            // Recency boost: history is ordered newest-first in Room
            val recencyBoost = 1.0 + 0.35 * (1.0 - (index.toDouble() / totalCount.toDouble()))

            val txDesc = AmountParser.stripAccents(tx.description.lowercase()).trim()
            if (txDesc.isBlank()) return@forEachIndexed

            var matchScore = 0.0

            // Exact description match (e.g. "Pan" == "pan")
            if (normalizedDesc.isNotEmpty() && txDesc == normalizedDesc) {
                matchScore += 14.0
            } else if (txDesc.length >= 3 && (normalizedDesc.contains(txDesc) || normalizedInput.contains(txDesc))) {
                matchScore += 9.0
            } else {
                // Stemmed token overlap + fuzzy trigram similarity
                val txTokens = tokenize(txDesc)
                val txStems = txTokens.map { spanishStem(it) }.toSet()

                val exactOverlap = inputTokens.intersect(txTokens)
                val stemOverlap = inputStems.intersect(txStems)

                matchScore += exactOverlap.size * 6.5
                matchScore += (stemOverlap.size - exactOverlap.size).coerceAtLeast(0) * 5.0

                if (matchScore == 0.0 && normalizedDesc.length >= 4 && txDesc.length >= 4) {
                    val sim = trigramSimilarity(normalizedDesc, txDesc)
                    if (sim >= 0.58) {
                        matchScore += sim * 6.0
                    }
                }
            }

            if (matchScore > 0.0) {
                val weighted = matchScore * typeMultiplier * recencyBoost
                categoryScores[tx.category] = (categoryScores[tx.category] ?: 0.0) + weighted
            }
        }

        val winner = categoryScores.maxByOrNull { it.value } ?: return null
        return if (winner.value >= 5.0) winner.key else null
    }

    internal fun spanishStem(word: String): String {
        val w = AmountParser.stripAccents(word.lowercase().trim())
        if (w.length <= 3) return w

        // Common Spanish diminutives & nominal suffixes
        val suffixes = listOf(
            "amientos", "imientos", "amiento", "imiento",
            "aciones", "iciones", "acion", "icion",
            "citos", "citas", "cito", "cita",
            "itos", "itas", "ito", "ita",
            "erias", "eria",
            "ces", "es", "s"
        )
        for (suffix in suffixes) {
            if (w.endsWith(suffix) && w.length - suffix.length >= 3) {
                val stem = w.dropLast(suffix.length)
                // Restore z from -ces (e.g. "arroz" / "lapices" -> "lapiz")
                return if (suffix == "ces") "${stem}z" else stem
            }
        }
        return w
    }

    internal fun fuzzyTokenSimilarity(a: String, b: String): Double {
        if (a == b) return 1.0
        val maxLen = maxOf(a.length, b.length)
        if (maxLen == 0) return 0.0
        if (kotlin.math.abs(a.length - b.length) > 2) return 0.0
        val dist = levenshteinDistance(a, b)
        val editSim = 1.0 - (dist.toDouble() / maxLen.toDouble())
        val triSim = trigramSimilarity(a, b)
        return maxOf(editSim, triSim)
    }

    internal fun levenshteinDistance(a: String, b: String): Int {
        val m = a.length
        val n = b.length
        val prev = IntArray(n + 1) { it }
        val curr = IntArray(n + 1)
        for (i in 1..m) {
            curr[0] = i
            for (j in 1..n) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = minOf(
                    curr[j - 1] + 1,
                    prev[j] + 1,
                    prev[j - 1] + cost
                )
            }
            System.arraycopy(curr, 0, prev, 0, n + 1)
        }
        return prev[n]
    }

    internal fun trigramSimilarity(a: String, b: String): Double {
        if (a == b) return 1.0
        val triA = trigrams(a)
        val triB = trigrams(b)
        if (triA.isEmpty() || triB.isEmpty()) return 0.0
        val intersection = triA.intersect(triB).size.toDouble()
        val union = triA.union(triB).size.toDouble()
        return intersection / union
    }

    private fun trigrams(word: String): Set<String> {
        val padded = " $word "
        if (padded.length < 3) return setOf(padded)
        val set = HashSet<String>(padded.length)
        for (i in 0..padded.length - 3) {
            set += padded.substring(i, i + 3)
        }
        return set
    }

    private fun tokenize(text: String): Set<String> =
        Regex("[a-z0-9]+")
            .findAll(text)
            .map { it.value }
            .filter { token ->
                token !in stopWords &&
                    (token.length >= 3 || token in setOf("d1", "nu", "pan", "gas", "bus", "luz", "mio", "bar", "gym", "eps", "etb", "epm", "ara", "oma", "kfc", "wok", "hbo", "max", "vpn", "cdt"))
            }
            .toSet()
}
