package com.platitalk.app.data.csv

import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.TransactionType
import com.platitalk.app.domain.repository.TransactionRepository
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

data class CsvImportResult(
    val importedCount: Int,
    val skippedDuplicates: Int,
    val skippedInvalid: Int
)

@Singleton
class CsvImporter @Inject constructor(
    private val transactionRepository: TransactionRepository
) {
    companion object {
        const val MAX_CSV_BYTES = 15 * 1024 * 1024 // 15 MB defensive ceiling
        private const val MAX_DESCRIPTION_LENGTH = 200
        private const val MAX_CATEGORY_LENGTH = 60
        private const val MAX_CURRENCY_LENGTH = 10
        private val DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")
        private val TIME_REGEX = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")
        private val FORMULA_TRIGGER_CHARS = charArrayOf('=', '+', '-', '@', '\t', '\r')
    }

    suspend fun importFromStream(inputStream: InputStream): CsvImportResult {
        val bytes = readBoundedBytes(inputStream, MAX_CSV_BYTES)
        return importFromString(String(bytes, StandardCharsets.UTF_8))
    }

    suspend fun importFromString(csvContent: String): CsvImportResult {
        val parsed = parseRows(csvContent)
        var imported = 0
        var duplicates = 0
        val invalid = parsed.invalidCount

        val seenInBatch = mutableSetOf<String>()
        val toInsert = mutableListOf<Transaction>()

        for (tx in parsed.transactions) {
            val key = duplicateKey(tx.date, tx.time, tx.amount, tx.description)
            if (key in seenInBatch ||
                transactionRepository.existsDuplicate(tx.date, tx.time, tx.amount, tx.description)
            ) {
                duplicates++
            } else {
                seenInBatch += key
                toInsert += tx
                imported++
            }
        }

        if (toInsert.isNotEmpty()) {
            transactionRepository.insertAll(toInsert)
        }

        return CsvImportResult(
            importedCount = imported,
            skippedDuplicates = duplicates,
            skippedInvalid = invalid
        )
    }

    internal data class ParsedCsv(
        val transactions: List<Transaction>,
        val invalidCount: Int
    )

    internal fun parseRows(rawContent: String): ParsedCsv {
        val content = rawContent.removePrefix(CsvExporter.UTF8_BOM)
        val rows = parseRfc4180Rows(content)
        if (rows.isEmpty()) return ParsedCsv(emptyList(), 0)

        // Skip header row if first cell looks like "Fecha" or "Date"
        val startIndex = if (rows.first().firstOrNull()?.trim()?.lowercase() in setOf("fecha", "date")) 1 else 0

        val transactions = mutableListOf<Transaction>()
        var invalidCount = 0

        for (i in startIndex until rows.size) {
            val cols = rows[i]
            if (cols.all { it.isBlank() }) continue
            if (cols.size < 6) {
                invalidCount++
                continue
            }

            val date = cols[0].trim()
            val rawTime = cols[1].trim()
            val time = if (TIME_REGEX.matches(rawTime)) rawTime else "00:00"
            val type = TransactionType.fromCsv(cols[2])
            val description = unescapeFormulaGuard(cols[3].trim()).take(MAX_DESCRIPTION_LENGTH)
            val category = unescapeFormulaGuard(cols[4].trim())
                .ifBlank { "General" }
                .take(MAX_CATEGORY_LENGTH)
            val amountRaw = cols[5].trim().replace(".", "").replace(",", "").replace("$", "").trim()
            val amount = amountRaw.toLongOrNull()
            val currency = unescapeFormulaGuard(cols.getOrNull(6)?.trim().orEmpty())
                .ifBlank { "COP" }
                .take(MAX_CURRENCY_LENGTH)
            val ignoredRaw = cols.getOrNull(7)?.trim()?.lowercase() ?: ""
            val ignored = ignoredRaw in setOf("sí", "si", "true", "1", "yes")

            val validDate = DATE_REGEX.matches(date) && runCatching { LocalDate.parse(date) }.isSuccess
            if (!validDate || amount == null || amount <= 0 || description.isBlank()) {
                invalidCount++
                continue
            }

            transactions += Transaction(
                date = date,
                time = time,
                type = type,
                description = description,
                category = category,
                amount = amount,
                currency = currency,
                ignored = ignored
            )
        }

        return ParsedCsv(transactions, invalidCount)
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
                throw IllegalArgumentException("El archivo CSV supera el tamaño máximo permitido (15 MB)")
            }
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private fun unescapeFormulaGuard(value: String): String {
        if (value.length >= 2 && value[0] == '\'') {
            val next = value.substring(1).trimStart()
            if (next.isNotEmpty() && next[0] in FORMULA_TRIGGER_CHARS) {
                return value.substring(1)
            }
        }
        return value
    }

    private fun parseRfc4180Rows(content: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < content.length) {
            val c = content[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < content.length && content[i + 1] == '"') {
                        field.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(c)
                }
            } else {
                when (c) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow += field.toString()
                        field.clear()
                    }
                    '\r' -> {
                        if (i + 1 < content.length && content[i + 1] == '\n') i++
                        currentRow += field.toString()
                        field.clear()
                        rows += currentRow.toList()
                        currentRow.clear()
                    }
                    '\n' -> {
                        currentRow += field.toString()
                        field.clear()
                        rows += currentRow.toList()
                        currentRow.clear()
                    }
                    else -> field.append(c)
                }
            }
            i++
        }

        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow += field.toString()
            rows += currentRow.toList()
        }
        return rows
    }

    private fun duplicateKey(date: String, time: String, amount: Long, description: String): String =
        "${date.trim()}|${time.trim()}|$amount|${description.trim().lowercase()}"
}
