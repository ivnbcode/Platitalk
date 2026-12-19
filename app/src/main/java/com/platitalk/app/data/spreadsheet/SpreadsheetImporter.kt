package com.platitalk.app.data.spreadsheet

import com.platitalk.app.data.csv.CsvImporter
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Automatically detects whether an imported spreadsheet is a native Excel `.xlsx` (OOXML ZIP)
 * or a UTF-8 `.csv` file and delegates to the corresponding importer.
 */
@Singleton
class SpreadsheetImporter @Inject constructor(
    private val xlsxImporter: XlsxImporter,
    private val csvImporter: CsvImporter
) {
    companion object {
        private const val MAX_SPREADSHEET_BYTES = 15 * 1024 * 1024

        internal fun isZipHeader(bytes: ByteArray): Boolean =
            bytes.size >= 4 &&
                bytes[0] == 0x50.toByte() &&
                bytes[1] == 0x4B.toByte() &&
                bytes[2] == 0x03.toByte() &&
                bytes[3] == 0x04.toByte()
    }

    suspend fun importFromStream(inputStream: InputStream): SpreadsheetImportResult {
        val rawBytes = readBoundedBytes(inputStream, MAX_SPREADSHEET_BYTES)
        return importFromBytes(rawBytes)
    }

    suspend fun importFromBytes(rawBytes: ByteArray): SpreadsheetImportResult {
        return if (isZipHeader(rawBytes)) {
            xlsxImporter.importFromBytes(rawBytes)
        } else {
            val csvResult = csvImporter.importFromString(String(rawBytes, StandardCharsets.UTF_8))
            SpreadsheetImportResult(
                formatLabel = "CSV",
                importedCount = csvResult.importedCount,
                skippedDuplicates = csvResult.skippedDuplicates,
                skippedInvalid = csvResult.skippedInvalid
            )
        }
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
                throw IllegalArgumentException("El archivo supera el tamaño máximo permitido (15 MB)")
            }
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }
}
