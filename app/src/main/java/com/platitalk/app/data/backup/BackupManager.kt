package com.platitalk.app.data.backup

import androidx.room.withTransaction
import com.platitalk.app.BuildConfig
import com.platitalk.app.data.local.BudgetOverrideDao
import com.platitalk.app.data.local.BudgetOverrideEntity
import com.platitalk.app.data.local.PlatitalkDatabase
import com.platitalk.app.data.local.PreferencesDataStore
import com.platitalk.app.data.local.SubscriptionDao
import com.platitalk.app.data.local.TransactionDao
import com.platitalk.app.data.local.toDomain
import com.platitalk.app.data.local.toEntity
import com.platitalk.app.domain.model.Subscription
import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.usecase.EvaluateBudgetEventsUseCase
import com.platitalk.app.notifications.ReminderScheduler
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Arrays
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupManager @Inject constructor(
    private val database: PlatitalkDatabase,
    private val transactionDao: TransactionDao,
    private val subscriptionDao: SubscriptionDao,
    private val budgetOverrideDao: BudgetOverrideDao,
    private val preferencesDataStore: PreferencesDataStore,
    private val reminderScheduler: ReminderScheduler,
    private val evaluateBudgetEventsUseCase: EvaluateBudgetEventsUseCase
) {
    companion object {
        private const val DB_SCHEMA_VERSION = 2
        private val fileTimestampFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm")

        fun defaultBackupFileName(now: LocalDateTime = LocalDateTime.now()): String =
            "platitalk-backup-${now.format(fileTimestampFormatter)}.platitalk"

        internal fun subscriptionMergeKey(sub: Subscription): String =
            "${sub.description.trim().lowercase()}|${sub.dayOfMonth}|${sub.amount}|${sub.currency.trim().uppercase()}"

        internal fun transactionDuplicateKey(tx: Transaction): String =
            "${tx.date.trim()}|${tx.time.trim()}|${tx.amount}|${tx.description.trim().lowercase()}"

        /**
         * Pure merge planner used by [restoreBackup] and directly unit-tested without Android Room runtime.
         */
        internal fun planMerge(
            existingTransactions: List<Transaction>,
            existingSubscriptions: List<Subscription>,
            incomingTransactions: List<Transaction>,
            incomingSubscriptions: List<Subscription>
        ): MergePlan {
            val existingSubKeys = existingSubscriptions.associateBy { subscriptionMergeKey(it) }
            val subKeySeen = existingSubKeys.keys.toMutableSet()
            val subsToInsert = mutableListOf<Subscription>()
            val oldIdToExistingId = mutableMapOf<Long, Long>()
            val oldIdToNewSubIndex = mutableMapOf<Long, Int>()
            var subsSkipped = 0

            for (incoming in incomingSubscriptions) {
                val key = subscriptionMergeKey(incoming)
                val existing = existingSubKeys[key]
                if (existing != null) {
                    if (incoming.id > 0L) oldIdToExistingId[incoming.id] = existing.id
                    subsSkipped++
                } else if (key in subKeySeen) {
                    subsSkipped++
                } else {
                    subKeySeen += key
                    val newIndex = subsToInsert.size
                    subsToInsert += incoming.copy(id = 0L)
                    if (incoming.id > 0L) oldIdToNewSubIndex[incoming.id] = newIndex
                }
            }

            val existingTxKeys = existingTransactions.map { transactionDuplicateKey(it) }.toMutableSet()
            val txCandidates = mutableListOf<Transaction>()
            var txSkipped = 0

            for (incoming in incomingTransactions) {
                val key = transactionDuplicateKey(incoming)
                if (key in existingTxKeys) {
                    txSkipped++
                } else {
                    existingTxKeys += key
                    txCandidates += incoming
                }
            }

            return MergePlan(
                subscriptionsToInsert = subsToInsert,
                subscriptionsSkipped = subsSkipped,
                oldSubIdToExistingId = oldIdToExistingId,
                oldSubIdToNewIndex = oldIdToNewSubIndex,
                transactionsToInsert = txCandidates,
                transactionsSkipped = txSkipped
            )
        }
    }

    internal data class MergePlan(
        val subscriptionsToInsert: List<Subscription>,
        val subscriptionsSkipped: Int,
        val oldSubIdToExistingId: Map<Long, Long>,
        val oldSubIdToNewIndex: Map<Long, Int>,
        val transactionsToInsert: List<Transaction>,
        val transactionsSkipped: Int
    )

    suspend fun collectCurrentSummary(): BackupSummary {
        val txs = transactionDao.getAllSnapshot()
        val subs = subscriptionDao.getAllSnapshot()
        val overrides = budgetOverrideDao.getAllSnapshot()
        return BackupSummary(
            transactionsCount = txs.size,
            subscriptionsCount = subs.size,
            budgetOverridesCount = overrides.size,
            includesPreferences = true
        )
    }

    suspend fun exportBackup(
        outputStream: OutputStream,
        password: CharArray? = null,
        includePreferences: Boolean = true
    ): BackupSummary {
        val passwordCopy = password?.copyOf()
        return try {
            val (transactions, subscriptions, overrides) = database.withTransaction {
                Triple(
                    transactionDao.getAllSnapshot().map { it.toDomain() },
                    subscriptionDao.getAllSnapshot().map { it.toDomain() },
                    budgetOverrideDao.getAllSnapshot().map {
                        BackupBudgetOverride(
                            categoryKey = it.categoryKey,
                            customLimitAmount = it.customLimitAmount,
                            updatedAt = it.updatedAt
                        )
                    }
                )
            }
            val prefs = if (includePreferences) preferencesDataStore.getSnapshot() else null

            val payload = BackupPayload(
                transactions = transactions,
                subscriptions = subscriptions,
                budgetOverrides = overrides,
                preferences = prefs
            )
            val nowMs = System.currentTimeMillis()
            val bytes = BackupSerializer.encode(
                payload = payload,
                appVersionName = BuildConfig.VERSION_NAME,
                appVersionCode = BuildConfig.VERSION_CODE,
                dbSchemaVersion = DB_SCHEMA_VERSION,
                createdAtEpochMs = nowMs,
                password = passwordCopy
            )

            outputStream.write(bytes)
            outputStream.flush()

            val encrypted = passwordCopy != null && passwordCopy.isNotEmpty()
            preferencesDataStore.recordBackupExport(nowMs, encrypted)

            BackupSummary(
                transactionsCount = transactions.size,
                subscriptionsCount = subscriptions.size,
                budgetOverridesCount = overrides.size,
                includesPreferences = includePreferences
            )
        } finally {
            if (passwordCopy != null) {
                Arrays.fill(passwordCopy, '\u0000')
            }
        }
    }

    fun readAndInspect(inputStream: InputStream): BackupInspection {
        val rawBytes = readBoundedBytes(inputStream, BackupSerializer.MAX_BACKUP_FILE_BYTES)
        return BackupSerializer.inspect(rawBytes)
    }

    fun decryptBackup(rawBytes: ByteArray, password: CharArray): BackupInspection.Ready {
        val passwordCopy = password.copyOf()
        return try {
            BackupSerializer.decrypt(rawBytes, passwordCopy)
        } finally {
            Arrays.fill(passwordCopy, '\u0000')
        }
    }

    suspend fun restoreBackup(
        payload: BackupPayload,
        mode: RestoreMode,
        restorePreferences: Boolean
    ): RestoreResult {
        val dbResult = database.withTransaction {
            when (mode) {
                RestoreMode.REPLACE_ALL -> {
                    transactionDao.deleteAll()
                    subscriptionDao.deleteAll()
                    budgetOverrideDao.deleteAll()

                    if (payload.subscriptions.isNotEmpty()) {
                        subscriptionDao.insertAll(payload.subscriptions.map { it.toEntity() })
                    }
                    if (payload.transactions.isNotEmpty()) {
                        transactionDao.insertAll(payload.transactions.map { it.toEntity() })
                    }
                    if (payload.budgetOverrides.isNotEmpty()) {
                        budgetOverrideDao.upsertAll(
                            payload.budgetOverrides.map {
                                BudgetOverrideEntity(
                                    categoryKey = it.categoryKey,
                                    customLimitAmount = it.customLimitAmount,
                                    updatedAt = it.updatedAt
                                )
                            }
                        )
                    }
                    RestoreResult(
                        transactionsImported = payload.transactions.size,
                        transactionsSkipped = 0,
                        subscriptionsImported = payload.subscriptions.size,
                        subscriptionsSkipped = 0,
                        budgetOverridesRestored = payload.budgetOverrides.size,
                        preferencesRestored = false
                    )
                }

                RestoreMode.MERGE -> {
                    val existingSubs = subscriptionDao.getAllSnapshot().map { it.toDomain() }
                    val existingTxs = transactionDao.getAllSnapshot().map { it.toDomain() }
                    val plan = planMerge(
                        existingTransactions = existingTxs,
                        existingSubscriptions = existingSubs,
                        incomingTransactions = payload.transactions,
                        incomingSubscriptions = payload.subscriptions
                    )

                    val insertedSubIds = if (plan.subscriptionsToInsert.isNotEmpty()) {
                        subscriptionDao.insertAll(plan.subscriptionsToInsert.map { it.toEntity() })
                    } else {
                        emptyList()
                    }

                    val remappedTransactions = plan.transactionsToInsert.map { tx ->
                        val remappedSubId = tx.subscriptionId?.let { oldId ->
                            plan.oldSubIdToExistingId[oldId]
                                ?: plan.oldSubIdToNewIndex[oldId]?.let { idx -> insertedSubIds.getOrNull(idx) }
                        }
                        tx.copy(id = 0L, subscriptionId = remappedSubId).toEntity()
                    }

                    if (remappedTransactions.isNotEmpty()) {
                        transactionDao.insertAll(remappedTransactions)
                    }

                    if (payload.budgetOverrides.isNotEmpty()) {
                        budgetOverrideDao.upsertAll(
                            payload.budgetOverrides.map {
                                BudgetOverrideEntity(
                                    categoryKey = it.categoryKey,
                                    customLimitAmount = it.customLimitAmount,
                                    updatedAt = it.updatedAt
                                )
                            }
                        )
                    }

                    RestoreResult(
                        transactionsImported = remappedTransactions.size,
                        transactionsSkipped = plan.transactionsSkipped,
                        subscriptionsImported = plan.subscriptionsToInsert.size,
                        subscriptionsSkipped = plan.subscriptionsSkipped,
                        budgetOverridesRestored = payload.budgetOverrides.size,
                        preferencesRestored = false
                    )
                }
            }
        }

        var prefsApplied = false
        if (restorePreferences && payload.preferences != null) {
            preferencesDataStore.restoreUserPreferences(payload.preferences)
            reminderScheduler.rescheduleAll(payload.preferences.reminderConfig)
            prefsApplied = true
        }

        runCatching {
            evaluateBudgetEventsUseCase(emitSystemNotifications = false)
        }

        return dbResult.copy(preferencesRestored = prefsApplied)
    }

    private fun readBoundedBytes(inputStream: InputStream, maxBytes: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = inputStream.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) {
                throw BackupException.FileTooLarge()
            }
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }
}
