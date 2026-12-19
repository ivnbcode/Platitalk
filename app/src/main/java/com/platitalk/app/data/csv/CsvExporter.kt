package com.platitalk.app.data.csv

import com.platitalk.app.domain.model.Transaction
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CsvExporter @Inject constructor() {

    companion object {
        const val UTF8_BOM = "\uFEFF"
        const val HEADER = "Fecha,Hora,Tipo,Descripción,Categoría,Monto,Moneda,Ignorado"
        private val fileTimestampFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm")

        fun defaultFileName(now: LocalDateTime = LocalDateTime.now()): String =
            "platitalk-${now.format(fileTimestampFormatter)}.csv"
    }

    fun buildCsvString(transactions: List<Transaction>): String {
        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.append(HEADER)
        sb.append("\r\n")

        for (tx in transactions) {
            sb.append(escapeField(tx.date)).append(',')
            sb.append(escapeField(tx.time)).append(',')
            sb.append(escapeField(tx.type.csvLabel)).append(',')
            sb.append(escapeTextField(tx.description)).append(',')
            sb.append(escapeTextField(tx.category)).append(',')
            sb.append(tx.amount).append(',')
            sb.append(escapeTextField(tx.currency)).append(',')
            sb.append(if (tx.ignored) "Sí" else "")
            sb.append("\r\n")
        }
        return sb.toString()
    }

    fun writeToStream(transactions: List<Transaction>, outputStream: OutputStream) {
        OutputStreamWriter(outputStream, StandardCharsets.UTF_8).use { writer ->
            writer.write(buildCsvString(transactions))
            writer.flush()
        }
    }

    /**
     * Neutralizes spreadsheet formula injection (CWE-1236) for user-controlled text cells
     * while preserving lossless round-tripping in [CsvImporter].
     */
    private fun escapeTextField(value: String): String {
        val trimmedStart = value.trimStart()
        val guarded = if (trimmedStart.isNotEmpty() && trimmedStart[0] in FORMULA_TRIGGER_CHARS) {
            "'$value"
        } else {
            value
        }
        return escapeField(guarded)
    }

    private fun escapeField(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        return if (needsQuotes) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    private val FORMULA_TRIGGER_CHARS = charArrayOf('=', '+', '-', '@', '\t', '\r')
}
