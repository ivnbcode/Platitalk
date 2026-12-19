package com.platitalk.app.data.spreadsheet

import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.TransactionType
import com.platitalk.app.domain.repository.TransactionRepository
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.helpers.DefaultHandler
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.StringReader
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.zip.ZipInputStream
import javax.inject.Inject
import javax.inject.Singleton
import javax.xml.parsers.SAXParserFactory
import kotlin.math.roundToInt
import kotlin.math.roundToLong

data class SpreadsheetImportResult(
    val formatLabel: String,
    val importedCount: Int,
    val skippedDuplicates: Int,
    val skippedInvalid: Int
)

/**
 * Pure Kotlin OOXML (.xlsx) reader with zero external dependencies and hardened ZIP/XML guards
 * (bounded zip entry decompression + XXE entity blocking).
 * Supports files exported by Platitalk, Microsoft Excel, Google Sheets, and LibreOffice.
 */
@Singleton
class XlsxImporter @Inject constructor(
    private val transactionRepository: TransactionRepository
) {
    companion object {
        const val MAX_XLSX_FILE_BYTES = 15 * 1024 * 1024 // 15 MB
        private const val MAX_ZIP_ENTRIES = 120
        private const val MAX_ENTRY_UNCOMPRESSED_BYTES = 20 * 1024 * 1024
        private const val MAX_TOTAL_UNCOMPRESSED_BYTES = 35 * 1024 * 1024
        private const val MAX_DESCRIPTION_LENGTH = 200
        private const val MAX_CATEGORY_LENGTH = 60
        private const val MAX_CURRENCY_LENGTH = 10

        private val EXCEL_EPOCH = LocalDate.of(1899, 12, 30)
        private val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")
        private val SLASH_DMY_REGEX = Regex("^(\\d{1,2})/(\\d{1,2})/(\\d{4})$")
        private val SLASH_YMD_REGEX = Regex("^(\\d{4})/(\\d{1,2})/(\\d{1,2})$")
        private val TIME_HM_REGEX = Regex("^(\\d{1,2}):(\\d{2})(?::\\d{2})?$")
        private val FORMULA_TRIGGER_CHARS = charArrayOf('=', '+', '-', '@', '\t', '\r')
    }

    suspend fun importFromBytes(rawBytes: ByteArray): SpreadsheetImportResult {
        if (rawBytes.size > MAX_XLSX_FILE_BYTES) {
            throw IllegalArgumentException("El archivo Excel supera el tamaño máximo permitido (15 MB)")
        }
        val parsed = parseRows(rawBytes)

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

        return SpreadsheetImportResult(
            formatLabel = "Excel (.xlsx)",
            importedCount = imported,
            skippedDuplicates = duplicates,
            skippedInvalid = invalid
        )
    }

    suspend fun importFromStream(inputStream: InputStream): SpreadsheetImportResult {
        val rawBytes = readBoundedBytes(inputStream, MAX_XLSX_FILE_BYTES)
        return importFromBytes(rawBytes)
    }

    internal data class ParsedXlsx(
        val transactions: List<Transaction>,
        val invalidCount: Int
    )

    internal fun parseRows(rawBytes: ByteArray): ParsedXlsx {
        val entries = extractRelevantEntries(rawBytes)
        val sharedStrings = entries["xl/sharedstrings.xml"]?.let(::parseSharedStrings).orEmpty()
        val targetSheetPath = resolveTransactionsSheetPath(entries)
            ?: throw IllegalArgumentException("No se encontró ninguna hoja de cálculo válida en el archivo .xlsx")
        val sheetBytes = entries[targetSheetPath]
            ?: throw IllegalArgumentException("No se pudo leer la hoja de movimientos del archivo .xlsx")

        val rows = parseWorksheetRows(sheetBytes, sharedStrings)
        if (rows.isEmpty()) return ParsedXlsx(emptyList(), 0)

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

            val date = parseDateCell(cols[0])
            val time = parseTimeCell(cols[1])
            val type = TransactionType.fromCsv(cols[2])
            val description = unescapeFormulaGuard(cols[3].trim()).take(MAX_DESCRIPTION_LENGTH)
            val category = unescapeFormulaGuard(cols[4].trim())
                .ifBlank { "General" }
                .take(MAX_CATEGORY_LENGTH)
            val amount = parseAmountCell(cols[5])
            val currency = unescapeFormulaGuard(cols.getOrNull(6)?.trim().orEmpty())
                .ifBlank { "COP" }
                .take(MAX_CURRENCY_LENGTH)
            val ignoredRaw = cols.getOrNull(7)?.trim()?.lowercase().orEmpty()
            val ignored = ignoredRaw in setOf("sí", "si", "true", "1", "yes")

            if (date == null || amount == null || amount <= 0L || description.isBlank()) {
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

        return ParsedXlsx(transactions, invalidCount)
    }

    private fun extractRelevantEntries(rawBytes: ByteArray): Map<String, ByteArray> {
        val result = LinkedHashMap<String, ByteArray>()
        var entryCount = 0
        var totalUncompressed = 0L

        ZipInputStream(ByteArrayInputStream(rawBytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                entryCount++
                if (entryCount > MAX_ZIP_ENTRIES) {
                    throw IllegalArgumentException("El archivo Excel contiene demasiadas entradas internas")
                }
                if (entry.isDirectory) {
                    zis.closeEntry()
                    continue
                }
                val normalized = entry.name.replace('\\', '/').trimStart('/').lowercase(Locale.ROOT)
                val isNeeded = normalized == "xl/workbook.xml" ||
                    normalized == "xl/_rels/workbook.xml.rels" ||
                    normalized == "xl/sharedstrings.xml" ||
                    (normalized.startsWith("xl/worksheets/") && normalized.endsWith(".xml"))

                if (isNeeded) {
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(16 * 1024)
                    var entryBytes = 0L
                    while (true) {
                        val read = zis.read(buf)
                        if (read < 0) break
                        entryBytes += read
                        totalUncompressed += read
                        if (entryBytes > MAX_ENTRY_UNCOMPRESSED_BYTES || totalUncompressed > MAX_TOTAL_UNCOMPRESSED_BYTES) {
                            throw IllegalArgumentException("El archivo Excel supera el límite seguro de descompresión")
                        }
                        out.write(buf, 0, read)
                    }
                    result[normalized] = out.toByteArray()
                }
                zis.closeEntry()
            }
        }
        return result
    }

    private fun resolveTransactionsSheetPath(entries: Map<String, ByteArray>): String? {
        val workbookBytes = entries["xl/workbook.xml"]
        val relsBytes = entries["xl/_rels/workbook.xml.rels"]

        if (workbookBytes != null && relsBytes != null) {
            val sheets = parseWorkbookSheets(workbookBytes)
            val rels = parseWorkbookRels(relsBytes)
            val preferred = sheets.firstOrNull { (name, _) ->
                val lower = name.trim().lowercase(Locale.ROOT)
                lower == "movimientos" || lower == "transactions" || lower == "transacciones"
            } ?: sheets.firstOrNull()

            val target = preferred?.second?.let { rels[it] }
            if (target != null) {
                val normalized = normalizeWorksheetPath(target)
                if (normalized in entries) return normalized
            }
        }

        return entries.keys
            .filter { it.startsWith("xl/worksheets/") && it.endsWith(".xml") }
            .sorted()
            .firstOrNull()
    }

    private fun normalizeWorksheetPath(target: String): String {
        val clean = target.replace('\\', '/').trimStart('/')
        return if (clean.startsWith("xl/", ignoreCase = true)) {
            clean.lowercase(Locale.ROOT)
        } else {
            "xl/${clean.lowercase(Locale.ROOT)}"
        }
    }

    private fun parseWorkbookSheets(xmlBytes: ByteArray): List<Pair<String, String>> {
        val sheets = mutableListOf<Pair<String, String>>()
        parseXmlSafely(xmlBytes, object : DefaultHandler() {
            override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes?) {
                val tag = (localName?.ifEmpty { null } ?: qName.orEmpty()).substringAfter(':')
                if (tag == "sheet" && attributes != null) {
                    val name = attributes.getValue("name").orEmpty()
                    val rId = attributes.getValue("r:id")
                        ?: attributes.getValue("http://schemas.openxmlformats.org/officeDocument/2006/relationships", "id")
                        ?: ""
                    if (rId.isNotBlank()) {
                        sheets += name to rId
                    }
                }
            }
        })
        return sheets
    }

    private fun parseWorkbookRels(xmlBytes: ByteArray): Map<String, String> {
        val rels = mutableMapOf<String, String>()
        parseXmlSafely(xmlBytes, object : DefaultHandler() {
            override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes?) {
                val tag = (localName?.ifEmpty { null } ?: qName.orEmpty()).substringAfter(':')
                if (tag == "Relationship" && attributes != null) {
                    val id = attributes.getValue("Id").orEmpty()
                    val target = attributes.getValue("Target").orEmpty()
                    if (id.isNotBlank() && target.isNotBlank()) {
                        rels[id] = target
                    }
                }
            }
        })
        return rels
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val strings = mutableListOf<String>()
        parseXmlSafely(xmlBytes, object : DefaultHandler() {
            private var inSi = false
            private var inT = false
            private val current = StringBuilder()

            override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes?) {
                val tag = (localName?.ifEmpty { null } ?: qName.orEmpty()).substringAfter(':')
                when (tag) {
                    "si" -> {
                        inSi = true
                        current.clear()
                    }
                    "t" -> if (inSi) inT = true
                }
            }

            override fun characters(ch: CharArray?, start: Int, length: Int) {
                if (inSi && inT && ch != null) {
                    current.append(ch, start, length)
                }
            }

            override fun endElement(uri: String?, localName: String?, qName: String?) {
                val tag = (localName?.ifEmpty { null } ?: qName.orEmpty()).substringAfter(':')
                when (tag) {
                    "t" -> inT = false
                    "si" -> {
                        strings += current.toString()
                        inSi = false
                    }
                }
            }
        })
        return strings
    }

    private fun parseWorksheetRows(xmlBytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        parseXmlSafely(xmlBytes, object : DefaultHandler() {
            private var inRow = false
            private val currentRowCells = mutableMapOf<Int, String>()
            private var nextFallbackCol = 0

            private var inCell = false
            private var currentColIndex = 0
            private var currentCellType = ""
            private var inV = false
            private var inIs = false
            private var inT = false
            private val textBuf = StringBuilder()

            override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes?) {
                val tag = (localName?.ifEmpty { null } ?: qName.orEmpty()).substringAfter(':')
                when (tag) {
                    "row" -> {
                        inRow = true
                        currentRowCells.clear()
                        nextFallbackCol = 0
                    }
                    "c" -> if (inRow) {
                        inCell = true
                        val ref = attributes?.getValue("r").orEmpty()
                        currentColIndex = parseColumnIndex(ref) ?: nextFallbackCol
                        nextFallbackCol = currentColIndex + 1
                        currentCellType = attributes?.getValue("t").orEmpty()
                        textBuf.clear()
                    }
                    "v" -> if (inCell) inV = true
                    "is" -> if (inCell) inIs = true
                    "t" -> if (inCell && inIs) inT = true
                }
            }

            override fun characters(ch: CharArray?, start: Int, length: Int) {
                if (ch != null && (inV || (inIs && inT))) {
                    textBuf.append(ch, start, length)
                }
            }

            override fun endElement(uri: String?, localName: String?, qName: String?) {
                val tag = (localName?.ifEmpty { null } ?: qName.orEmpty()).substringAfter(':')
                when (tag) {
                    "v" -> inV = false
                    "t" -> inT = false
                    "is" -> inIs = false
                    "c" -> if (inCell) {
                        val raw = textBuf.toString()
                        val resolved = when (currentCellType) {
                            "s" -> raw.trim().toIntOrNull()?.let { sharedStrings.getOrNull(it) }.orEmpty()
                            "b" -> if (raw.trim() == "1" || raw.equals("true", ignoreCase = true)) "true" else "false"
                            else -> raw
                        }
                        if (currentColIndex in 0..32) {
                            currentRowCells[currentColIndex] = resolved
                        }
                        inCell = false
                    }
                    "row" -> if (inRow) {
                        val maxCol = currentRowCells.keys.maxOrNull() ?: -1
                        if (maxCol >= 0) {
                            val list = List(maxCol + 1) { idx -> currentRowCells[idx].orEmpty() }
                            rows += list
                        }
                        inRow = false
                    }
                }
            }
        })
        return rows
    }

    /**
     * Parses XML with SAX while blocking external DTDs / XXE resolution.
     */
    private fun parseXmlSafely(xmlBytes: ByteArray, handler: DefaultHandler) {
        val factory = SAXParserFactory.newInstance().apply {
            isNamespaceAware = false
            isValidating = false
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        }
        val parser = factory.newSAXParser()
        val safeHandler = object : DefaultHandler() {
            override fun resolveEntity(publicId: String?, systemId: String?): InputSource =
                InputSource(StringReader(""))

            override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes?) =
                handler.startElement(uri, localName, qName, attributes)

            override fun characters(ch: CharArray?, start: Int, length: Int) =
                handler.characters(ch, start, length)

            override fun endElement(uri: String?, localName: String?, qName: String?) =
                handler.endElement(uri, localName, qName)
        }
        parser.parse(ByteArrayInputStream(xmlBytes), safeHandler)
    }

    internal fun parseDateCell(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        if (ISO_DATE_REGEX.matches(trimmed)) {
            return runCatching { LocalDate.parse(trimmed).format(DateTimeFormatter.ISO_LOCAL_DATE) }.getOrNull()
        }
        SLASH_DMY_REGEX.matchEntire(trimmed)?.let { m ->
            val day = m.groupValues[1].toIntOrNull() ?: return null
            val month = m.groupValues[2].toIntOrNull() ?: return null
            val year = m.groupValues[3].toIntOrNull() ?: return null
            return runCatching { LocalDate.of(year, month, day).format(DateTimeFormatter.ISO_LOCAL_DATE) }.getOrNull()
        }
        SLASH_YMD_REGEX.matchEntire(trimmed)?.let { m ->
            val year = m.groupValues[1].toIntOrNull() ?: return null
            val month = m.groupValues[2].toIntOrNull() ?: return null
            val day = m.groupValues[3].toIntOrNull() ?: return null
            return runCatching { LocalDate.of(year, month, day).format(DateTimeFormatter.ISO_LOCAL_DATE) }.getOrNull()
        }

        // Excel serial date (days since 1899-12-30; e.g. 46369 -> 2026-12-13)
        val serial = trimmed.toDoubleOrNull()
        if (serial != null && serial in 20_000.0..80_000.0) {
            return runCatching {
                EXCEL_EPOCH.plusDays(serial.toLong()).format(DateTimeFormatter.ISO_LOCAL_DATE)
            }.getOrNull()
        }
        return null
    }

    internal fun parseTimeCell(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "00:00"

        TIME_HM_REGEX.matchEntire(trimmed)?.let { m ->
            val hour = m.groupValues[1].toIntOrNull() ?: return "00:00"
            val minute = m.groupValues[2].toIntOrNull() ?: return "00:00"
            if (hour in 0..23 && minute in 0..59) {
                return String.format(Locale.US, "%02d:%02d", hour, minute)
            }
        }

        // Excel fractional day time (0.5 -> 12:00, 0.6104166... -> 14:39)
        val num = trimmed.toDoubleOrNull()
        if (num != null && num >= 0.0) {
            val fraction = num - num.toLong()
            if (fraction in 0.0..1.0) {
                val totalMinutes = (fraction * 24.0 * 60.0).roundToInt().coerceIn(0, 23 * 60 + 59)
                val hour = totalMinutes / 60
                val minute = totalMinutes % 60
                return String.format(Locale.US, "%02d:%02d", hour, minute)
            }
        }
        return "00:00"
    }

    internal fun parseAmountCell(raw: String): Long? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        // Numeric cell from Excel (e.g. "16000" or "16000.0")
        trimmed.toDoubleOrNull()?.let { d ->
            if (d.isFinite() && d > 0.0 && d <= Long.MAX_VALUE.toDouble()) {
                return d.roundToLong()
            }
        }
        // Formatted currency text (e.g. "$16.000" or "16,000")
        val normalized = trimmed.replace(".", "").replace(",", "").replace("$", "").replace(" ", "")
        return normalized.toLongOrNull()
    }

    private fun parseColumnIndex(cellRef: String): Int? {
        var col = 0
        var hasLetters = false
        for (ch in cellRef) {
            if (ch in 'A'..'Z') {
                col = col * 26 + (ch - 'A' + 1)
                hasLetters = true
            } else if (ch in 'a'..'z') {
                col = col * 26 + (ch - 'a' + 1)
                hasLetters = true
            } else {
                break
            }
        }
        return if (hasLetters) col - 1 else null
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

    private fun readBoundedBytes(inputStream: InputStream, maxBytes: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = inputStream.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) {
                throw IllegalArgumentException("El archivo Excel supera el tamaño máximo permitido (15 MB)")
            }
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private fun duplicateKey(date: String, time: String, amount: Long, description: String): String =
        "${date.trim()}|${time.trim()}|$amount|${description.trim().lowercase()}"
}
