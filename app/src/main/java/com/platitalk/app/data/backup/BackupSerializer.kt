package com.platitalk.app.data.backup

import com.platitalk.app.domain.model.AppThemeMode
import com.platitalk.app.domain.model.BudgetCoachTone
import com.platitalk.app.domain.model.BudgetPreferencesState
import com.platitalk.app.domain.model.GlassIntensity
import com.platitalk.app.domain.model.ReminderConfig
import com.platitalk.app.domain.model.Subscription
import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.TransactionType
import com.platitalk.app.domain.model.UserPreferences
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.charset.StandardCharsets
import java.time.LocalDate
import java.util.Base64
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Encodes and decodes versioned `.platitalk` binary backup envelopes:
 *   [4B magic "PTKB"][1B formatVersion][1B flags][4B headerLen][headerJson UTF-8][payloadBytes]
 *
 * When encrypted, `headerJson` is passed as AES-GCM AAD so metadata tampering is detected.
 */
internal object BackupSerializer {

    private val MAGIC = byteArrayOf('P'.code.toByte(), 'T'.code.toByte(), 'K'.code.toByte(), 'B'.code.toByte())
    const val CURRENT_FORMAT_VERSION = 1
    private const val FLAG_ENCRYPTED: Int = 0x01
    private const val FLAG_GZIP: Int = 0x02

    const val MAX_BACKUP_FILE_BYTES = 25 * 1024 * 1024 // 25 MB
    const val MAX_DECOMPRESSED_BYTES = 50 * 1024 * 1024 // 50 MB zip-bomb ceiling
    private const val MAX_HEADER_BYTES = 64 * 1024

    private val TIME_REGEX = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")

    fun encode(
        payload: BackupPayload,
        appVersionName: String,
        appVersionCode: Int,
        dbSchemaVersion: Int,
        createdAtEpochMs: Long = System.currentTimeMillis(),
        password: CharArray? = null,
        pbkdf2Iterations: Int = BackupCrypto.DEFAULT_PBKDF2_ITERATIONS
    ): ByteArray {
        val jsonText = encodePayloadJson(payload)
        val compressed = gzipCompress(jsonText.toByteArray(StandardCharsets.UTF_8))

        val encrypted = password != null && password.isNotEmpty()
        val headerBytes: ByteArray
        val bodyBytes: ByteArray

        if (encrypted) {
            val salt = BackupCrypto.generateSalt()
            val iv = BackupCrypto.generateIv()
            val header = BackupEnvelopeHeader(
                formatVersion = CURRENT_FORMAT_VERSION,
                createdAtEpochMs = createdAtEpochMs,
                appVersionName = appVersionName,
                appVersionCode = appVersionCode,
                dbSchemaVersion = dbSchemaVersion,
                encrypted = true,
                kdf = BackupCrypto.KDF_ALGORITHM,
                iterations = pbkdf2Iterations,
                saltBase64 = Base64.getEncoder().encodeToString(salt),
                ivBase64 = Base64.getEncoder().encodeToString(iv),
                payloadSha256 = null
            )
            headerBytes = encodeHeaderJson(header).toByteArray(StandardCharsets.UTF_8)
            val enc = BackupCrypto.encrypt(
                plaintext = compressed,
                password = password!!,
                aad = headerBytes,
                salt = salt,
                iv = iv,
                iterations = pbkdf2Iterations
            )
            bodyBytes = enc.ciphertext
        } else {
            val header = BackupEnvelopeHeader(
                formatVersion = CURRENT_FORMAT_VERSION,
                createdAtEpochMs = createdAtEpochMs,
                appVersionName = appVersionName,
                appVersionCode = appVersionCode,
                dbSchemaVersion = dbSchemaVersion,
                encrypted = false,
                payloadSha256 = BackupCrypto.sha256Hex(compressed)
            )
            headerBytes = encodeHeaderJson(header).toByteArray(StandardCharsets.UTF_8)
            bodyBytes = compressed
        }

        val flags = FLAG_GZIP or (if (encrypted) FLAG_ENCRYPTED else 0)
        val out = ByteArrayOutputStream(MAGIC.size + 6 + headerBytes.size + bodyBytes.size)
        DataOutputStream(out).use { dos ->
            dos.write(MAGIC)
            dos.writeByte(CURRENT_FORMAT_VERSION)
            dos.writeByte(flags)
            dos.writeInt(headerBytes.size)
            dos.write(headerBytes)
            dos.write(bodyBytes)
        }
        return out.toByteArray()
    }

    fun inspect(rawBytes: ByteArray): BackupInspection {
        val parsed = parseContainer(rawBytes)
        return if (parsed.header.encrypted) {
            BackupInspection.NeedsPassword(header = parsed.header, rawBytes = rawBytes)
        } else {
            val expectedSha = parsed.header.payloadSha256
            if (expectedSha.isNullOrBlank() ||
                !BackupCrypto.sha256Hex(parsed.bodyBytes).equals(expectedSha, ignoreCase = true)
            ) {
                throw BackupException.CorruptedData("La verificación de integridad de la copia falló")
            }
            val jsonBytes = if (parsed.isGzip) gzipDecompressBounded(parsed.bodyBytes) else parsed.bodyBytes
            val payload = decodePayloadJson(String(jsonBytes, StandardCharsets.UTF_8))
            BackupInspection.Ready(header = parsed.header, payload = payload)
        }
    }

    fun decrypt(rawBytes: ByteArray, password: CharArray): BackupInspection.Ready {
        val parsed = parseContainer(rawBytes)
        val header = parsed.header
        if (!header.encrypted) {
            val ready = inspect(rawBytes)
            return ready as BackupInspection.Ready
        }
        if (password.isEmpty()) {
            throw BackupException.WrongPassword()
        }
        if (header.kdf != BackupCrypto.KDF_ALGORITHM) {
            throw BackupException.CorruptedData("Algoritmo de derivación no soportado")
        }
        val salt = runCatching { Base64.getDecoder().decode(header.saltBase64) }
            .getOrElse { throw BackupException.CorruptedData() }
        val iv = runCatching { Base64.getDecoder().decode(header.ivBase64) }
            .getOrElse { throw BackupException.CorruptedData() }
        val iterations = header.iterations ?: throw BackupException.CorruptedData()

        val decrypted = BackupCrypto.decrypt(
            ciphertext = parsed.bodyBytes,
            password = password,
            salt = salt,
            iv = iv,
            aad = parsed.headerBytes,
            iterations = iterations
        )
        val jsonBytes = if (parsed.isGzip) gzipDecompressBounded(decrypted) else decrypted
        val payload = decodePayloadJson(String(jsonBytes, StandardCharsets.UTF_8))
        return BackupInspection.Ready(header = header, payload = payload)
    }

    private data class ParsedContainer(
        val header: BackupEnvelopeHeader,
        val headerBytes: ByteArray,
        val bodyBytes: ByteArray,
        val isGzip: Boolean
    )

    private fun parseContainer(rawBytes: ByteArray): ParsedContainer {
        if (rawBytes.size > MAX_BACKUP_FILE_BYTES) {
            throw BackupException.FileTooLarge()
        }
        if (rawBytes.size < MAGIC.size + 6) {
            throw BackupException.InvalidFormat()
        }
        for (i in MAGIC.indices) {
            if (rawBytes[i] != MAGIC[i]) throw BackupException.InvalidFormat()
        }

        val dis = DataInputStream(ByteArrayInputStream(rawBytes))
        dis.skipBytes(MAGIC.size)
        val version = dis.readUnsignedByte()
        if (version <= 0 || version > CURRENT_FORMAT_VERSION) {
            throw BackupException.UnsupportedVersion(version)
        }
        val flags = dis.readUnsignedByte()
        val headerLen = dis.readInt()
        if (headerLen < 2 || headerLen > MAX_HEADER_BYTES || MAGIC.size + 6 + headerLen > rawBytes.size) {
            throw BackupException.CorruptedData()
        }

        val headerBytes = ByteArray(headerLen)
        dis.readFully(headerBytes)
        val bodyBytes = ByteArray(rawBytes.size - (MAGIC.size + 6 + headerLen))
        dis.readFully(bodyBytes)

        val header = decodeHeaderJson(String(headerBytes, StandardCharsets.UTF_8), version, flags)
        return ParsedContainer(
            header = header,
            headerBytes = headerBytes,
            bodyBytes = bodyBytes,
            isGzip = (flags and FLAG_GZIP) != 0
        )
    }

    private fun encodeHeaderJson(h: BackupEnvelopeHeader): String {
        val map = linkedMapOf<String, Any?>(
            "formatVersion" to h.formatVersion,
            "createdAtEpochMs" to h.createdAtEpochMs,
            "appVersionName" to h.appVersionName,
            "appVersionCode" to h.appVersionCode,
            "dbSchemaVersion" to h.dbSchemaVersion,
            "encrypted" to h.encrypted
        )
        if (h.encrypted) {
            map["kdf"] = h.kdf
            map["iterations"] = h.iterations
            map["salt"] = h.saltBase64
            map["iv"] = h.ivBase64
        } else {
            map["payloadSha256"] = h.payloadSha256
        }
        return MiniJson.encodeObject(map)
    }

    private fun decodeHeaderJson(
        rawJson: String,
        binaryVersion: Int,
        flags: Int
    ): BackupEnvelopeHeader {
        val obj = runCatching { MiniJson.parseObject(rawJson) }
            .getOrElse { throw BackupException.CorruptedData("Encabezado JSON inválido") }

        val encrypted = (flags and FLAG_ENCRYPTED) != 0
        if (obj.optBoolean("encrypted", encrypted) != encrypted) {
            throw BackupException.CorruptedData("Inconsistencia en el encabezado del respaldo")
        }

        return BackupEnvelopeHeader(
            formatVersion = obj.optInt("formatVersion", binaryVersion),
            createdAtEpochMs = obj.optLong("createdAtEpochMs", 0L),
            appVersionName = obj.optString("appVersionName", "desconocida"),
            appVersionCode = obj.optInt("appVersionCode", 0),
            dbSchemaVersion = obj.optInt("dbSchemaVersion", 1),
            encrypted = encrypted,
            kdf = obj.optNullableString("kdf"),
            iterations = obj.optNullableInt("iterations"),
            saltBase64 = obj.optNullableString("salt"),
            ivBase64 = obj.optNullableString("iv"),
            payloadSha256 = obj.optNullableString("payloadSha256")
        )
    }

    private fun encodePayloadJson(payload: BackupPayload): String {
        val txList = payload.transactions.map { tx ->
            linkedMapOf<String, Any?>(
                "id" to tx.id,
                "date" to tx.date,
                "time" to tx.time,
                "type" to tx.type.name,
                "description" to tx.description,
                "category" to tx.category,
                "amount" to tx.amount,
                "currency" to tx.currency,
                "ignored" to tx.ignored,
                "subscriptionId" to tx.subscriptionId,
                "createdAt" to tx.createdAt
            )
        }

        val subList = payload.subscriptions.map { sub ->
            linkedMapOf<String, Any?>(
                "id" to sub.id,
                "description" to sub.description,
                "category" to sub.category,
                "amount" to sub.amount,
                "currency" to sub.currency,
                "dayOfMonth" to sub.dayOfMonth,
                "billingTime" to sub.billingTime,
                "lastRegisteredMonth" to sub.lastRegisteredMonth,
                "active" to sub.active,
                "createdAt" to sub.createdAt
            )
        }

        val overrideList = payload.budgetOverrides.map { ov ->
            linkedMapOf<String, Any?>(
                "categoryKey" to ov.categoryKey,
                "customLimitAmount" to ov.customLimitAmount,
                "updatedAt" to ov.updatedAt
            )
        }

        val prefsMap = payload.preferences?.let { p ->
            linkedMapOf<String, Any?>(
                "themeMode" to p.themeMode.name,
                "glassIntensity" to p.glassIntensity.name,
                "reduceTransparency" to p.reduceTransparency,
                "hapticsEnabled" to p.hapticsEnabled,
                "reminderConfig" to linkedMapOf<String, Any?>(
                    "enabled" to p.reminderConfig.enabled,
                    "times" to p.reminderConfig.times,
                    "daysOfWeek" to p.reminderConfig.daysOfWeek.sorted(),
                    "smartModeOnlyIfNoEntriesToday" to p.reminderConfig.smartModeOnlyIfNoEntriesToday,
                    "quickReplyEnabled" to p.reminderConfig.quickReplyEnabled
                ),
                "budget" to linkedMapOf<String, Any?>(
                    "unlocked" to p.budget.unlocked,
                    "unlockCelebrated" to p.budget.unlockCelebrated,
                    "highestTierNotified" to p.budget.highestTierNotified,
                    "coachTone" to p.budget.coachTone.name,
                    "notificationsEnabled" to p.budget.notificationsEnabled,
                    "notifiedEventsMonth" to p.budget.notifiedEventsMonth,
                    "notifiedEvents" to p.budget.notifiedEvents.sorted(),
                    "lastVerdictMonth" to p.budget.lastVerdictMonth
                )
            )
        }

        return MiniJson.encodeObject(
            linkedMapOf(
                "transactions" to txList,
                "subscriptions" to subList,
                "budgetOverrides" to overrideList,
                "preferences" to prefsMap
            )
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun decodePayloadJson(rawJson: String): BackupPayload {
        val root = runCatching { MiniJson.parseObject(rawJson) }
            .getOrElse { throw BackupException.CorruptedData("Contenido del respaldo inválido") }

        val rawTxs = root["transactions"] as? List<*>
            ?: throw BackupException.CorruptedData("Falta la lista de movimientos")
        val transactions = rawTxs.mapNotNull { entry ->
            val obj = entry as? Map<String, Any?> ?: return@mapNotNull null
            val date = obj.optString("date", "").trim()
            if (runCatching { LocalDate.parse(date) }.isFailure) return@mapNotNull null
            val rawTime = obj.optString("time", "00:00").trim()
            val time = if (TIME_REGEX.matches(rawTime)) rawTime else "00:00"
            val amount = obj.optLong("amount", 0L)
            val description = obj.optString("description", "").trim().take(200)
            if (amount <= 0L || description.isBlank()) return@mapNotNull null

            val typeName = obj.optString("type", TransactionType.GASTO.name)
            val type = TransactionType.entries.firstOrNull { it.name == typeName } ?: TransactionType.GASTO
            Transaction(
                id = obj.optLong("id", 0L).coerceAtLeast(0L),
                date = date,
                time = time,
                type = type,
                description = description,
                category = obj.optString("category", "General").trim().ifBlank { "General" }.take(60),
                amount = amount,
                currency = obj.optString("currency", "COP").trim().ifBlank { "COP" }.take(10),
                ignored = obj.optBoolean("ignored", false),
                subscriptionId = obj.optNullableLong("subscriptionId")?.takeIf { it > 0L },
                createdAt = obj.optLong("createdAt", System.currentTimeMillis())
            )
        }

        val rawSubs = (root["subscriptions"] as? List<*>) ?: emptyList<Any?>()
        val subscriptions = rawSubs.mapNotNull { entry ->
            val obj = entry as? Map<String, Any?> ?: return@mapNotNull null
            val description = obj.optString("description", "").trim().take(200)
            val amount = obj.optLong("amount", 0L)
            if (description.isBlank() || amount <= 0L) return@mapNotNull null
            val rawTime = obj.optString("billingTime", "09:00").trim()
            val billingTime = if (TIME_REGEX.matches(rawTime)) rawTime else "09:00"
            Subscription(
                id = obj.optLong("id", 0L).coerceAtLeast(0L),
                description = description,
                category = obj.optString("category", "Suscripciones").trim().ifBlank { "Suscripciones" }.take(60),
                amount = amount,
                currency = obj.optString("currency", "COP").trim().ifBlank { "COP" }.take(10),
                dayOfMonth = obj.optInt("dayOfMonth", 1).coerceIn(1, 31),
                billingTime = billingTime,
                lastRegisteredMonth = obj.optNullableString("lastRegisteredMonth")?.take(7),
                active = obj.optBoolean("active", true),
                createdAt = obj.optLong("createdAt", System.currentTimeMillis())
            )
        }

        val rawOverrides = (root["budgetOverrides"] as? List<*>) ?: emptyList<Any?>()
        val overrides = rawOverrides.mapNotNull { entry ->
            val obj = entry as? Map<String, Any?> ?: return@mapNotNull null
            val key = obj.optString("categoryKey", "").trim().take(80)
            if (key.isBlank()) return@mapNotNull null
            BackupBudgetOverride(
                categoryKey = key,
                customLimitAmount = obj.optLong("customLimitAmount", 0L).coerceAtLeast(0L),
                updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
            )
        }

        val prefsObj = root["preferences"] as? Map<String, Any?>
        val preferences = prefsObj?.let { p ->
            val themeName = p.optString("themeMode", AppThemeMode.SISTEMA.name)
            val intensityName = p.optString("glassIntensity", GlassIntensity.EQUILIBRADO.name)
            val remObj = p["reminderConfig"] as? Map<String, Any?>
            val budgetObj = p["budget"] as? Map<String, Any?>

            val times = (remObj?.get("times") as? List<*>)
                ?.mapNotNull { it?.toString()?.trim() }
                ?.filter { TIME_REGEX.matches(it) }
                ?.distinct()
                ?.sorted()
                ?.ifEmpty { listOf("13:30", "20:30") }
                ?: listOf("13:30", "20:30")

            val days = (remObj?.get("daysOfWeek") as? List<*>)
                ?.mapNotNull { (it as? Number)?.toInt() }
                ?.filter { it in 1..7 }
                ?.toSet()
                ?.ifEmpty { setOf(1, 2, 3, 4, 5, 6, 7) }
                ?: setOf(1, 2, 3, 4, 5, 6, 7)

            val coachToneName = budgetObj?.optString("coachTone", BudgetCoachTone.CON_CARACTER.name)
                ?: BudgetCoachTone.CON_CARACTER.name

            val notifiedEvents = (budgetObj?.get("notifiedEvents") as? List<*>)
                ?.mapNotNull { it?.toString()?.take(120) }
                ?.toSet()
                ?: emptySet()

            UserPreferences(
                themeMode = AppThemeMode.entries.firstOrNull { it.name == themeName } ?: AppThemeMode.SISTEMA,
                glassIntensity = GlassIntensity.entries.firstOrNull { it.name == intensityName }
                    ?: GlassIntensity.EQUILIBRADO,
                reduceTransparency = p.optBoolean("reduceTransparency", false),
                hapticsEnabled = p.optBoolean("hapticsEnabled", true),
                reminderConfig = ReminderConfig(
                    enabled = remObj?.optBoolean("enabled", false) ?: false,
                    times = times,
                    daysOfWeek = days,
                    smartModeOnlyIfNoEntriesToday = remObj?.optBoolean("smartModeOnlyIfNoEntriesToday", true) ?: true,
                    quickReplyEnabled = remObj?.optBoolean("quickReplyEnabled", true) ?: true
                ),
                budget = BudgetPreferencesState(
                    unlocked = budgetObj?.optBoolean("unlocked", false) ?: false,
                    unlockCelebrated = budgetObj?.optBoolean("unlockCelebrated", false) ?: false,
                    highestTierNotified = budgetObj?.optInt("highestTierNotified", 0)?.coerceAtLeast(0) ?: 0,
                    coachTone = BudgetCoachTone.entries.firstOrNull { it.name == coachToneName }
                        ?: BudgetCoachTone.CON_CARACTER,
                    notificationsEnabled = budgetObj?.optBoolean("notificationsEnabled", true) ?: true,
                    notifiedEventsMonth = budgetObj?.optString("notifiedEventsMonth", "") ?: "",
                    notifiedEvents = notifiedEvents,
                    lastVerdictMonth = budgetObj?.optString("lastVerdictMonth", "") ?: ""
                )
            )
        }

        return BackupPayload(
            transactions = transactions,
            subscriptions = subscriptions,
            budgetOverrides = overrides,
            preferences = preferences
        )
    }

    private fun gzipCompress(input: ByteArray): ByteArray {
        val baos = ByteArrayOutputStream()
        GZIPOutputStream(baos).use { gzip ->
            gzip.write(input)
        }
        return baos.toByteArray()
    }

    private fun gzipDecompressBounded(compressed: ByteArray): ByteArray {
        return try {
            val baos = ByteArrayOutputStream()
            GZIPInputStream(ByteArrayInputStream(compressed)).use { gzip ->
                val buffer = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = gzip.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_DECOMPRESSED_BYTES) {
                        throw BackupException.FileTooLarge("El contenido descomprimido supera el límite seguro")
                    }
                    baos.write(buffer, 0, read)
                }
            }
            baos.toByteArray()
        } catch (err: BackupException) {
            throw err
        } catch (_: Exception) {
            throw BackupException.CorruptedData()
        }
    }

    private fun Map<String, Any?>.optString(key: String, default: String): String =
        (this[key] as? String) ?: default

    private fun Map<String, Any?>.optNullableString(key: String): String? =
        this[key] as? String

    private fun Map<String, Any?>.optBoolean(key: String, default: Boolean): Boolean =
        (this[key] as? Boolean) ?: default

    private fun Map<String, Any?>.optInt(key: String, default: Int): Int =
        (this[key] as? Number)?.toInt() ?: default

    private fun Map<String, Any?>.optNullableInt(key: String): Int? =
        (this[key] as? Number)?.toInt()

    private fun Map<String, Any?>.optLong(key: String, default: Long): Long =
        (this[key] as? Number)?.toLong() ?: default

    private fun Map<String, Any?>.optNullableLong(key: String): Long? =
        (this[key] as? Number)?.toLong()
}
