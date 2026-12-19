package com.platitalk.app.data.backup

import androidx.compose.runtime.Immutable
import com.platitalk.app.domain.model.Subscription
import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.UserPreferences

@Immutable
data class BackupBudgetOverride(
    val categoryKey: String,
    val customLimitAmount: Long,
    val updatedAt: Long
)

@Immutable
data class BackupEnvelopeHeader(
    val formatVersion: Int,
    val createdAtEpochMs: Long,
    val appVersionName: String,
    val appVersionCode: Int,
    val dbSchemaVersion: Int,
    val encrypted: Boolean,
    val kdf: String? = null,
    val iterations: Int? = null,
    val saltBase64: String? = null,
    val ivBase64: String? = null,
    val payloadSha256: String? = null
)

@Immutable
data class BackupPayload(
    val transactions: List<Transaction>,
    val subscriptions: List<Subscription>,
    val budgetOverrides: List<BackupBudgetOverride>,
    val preferences: UserPreferences?
)

@Immutable
data class BackupSummary(
    val transactionsCount: Int,
    val subscriptionsCount: Int,
    val budgetOverridesCount: Int,
    val includesPreferences: Boolean
)

sealed interface BackupInspection {
    data class NeedsPassword(
        val header: BackupEnvelopeHeader,
        val rawBytes: ByteArray
    ) : BackupInspection

    data class Ready(
        val header: BackupEnvelopeHeader,
        val payload: BackupPayload
    ) : BackupInspection
}

enum class RestoreMode(val label: String) {
    MERGE("Combinar"),
    REPLACE_ALL("Reemplazar todo")
}

@Immutable
data class RestoreResult(
    val transactionsImported: Int,
    val transactionsSkipped: Int,
    val subscriptionsImported: Int,
    val subscriptionsSkipped: Int,
    val budgetOverridesRestored: Int,
    val preferencesRestored: Boolean
)

sealed class BackupException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class InvalidFormat(message: String = "El archivo no es una copia de seguridad válida de Platitalk") :
        BackupException(message)

    class UnsupportedVersion(version: Int) :
        BackupException("Esta copia de seguridad requiere una versión más reciente de Platitalk (formato v$version)")

    class WrongPassword :
        BackupException("Contraseña incorrecta o archivo modificado")

    class CorruptedData(message: String = "El archivo de copia de seguridad está dañado o incompleto") :
        BackupException(message)

    class FileTooLarge(message: String = "El archivo supera el tamaño máximo permitido (25 MB)") :
        BackupException(message)
}
