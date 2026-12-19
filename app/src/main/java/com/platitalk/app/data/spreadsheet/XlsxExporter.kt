package com.platitalk.app.data.spreadsheet

import com.platitalk.app.domain.model.Subscription
import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.TransactionType
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pure Kotlin OOXML (.xlsx) generator using Android's built-in ZipOutputStream (0 KB dependencies).
 * Produces a 3-sheet workbook compatible with Microsoft Excel, Google Sheets, and LibreOffice:
 *  1. Movimientos (real numeric amounts, auto-filter, formula-injection safe)
 *  2. Gastos fijos (recurring subscriptions)
 *  3. Resumen mensual (monthly income, expenses, and net balance)
 */
@Singleton
class XlsxExporter @Inject constructor() {

    companion object {
        const val MIME_TYPE_XLSX =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        private val fileTimestampFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm")
        private val FORMULA_TRIGGER_CHARS = charArrayOf('=', '+', '-', '@', '\t', '\r')

        fun defaultFileName(now: LocalDateTime = LocalDateTime.now()): String =
            "platitalk-${now.format(fileTimestampFormatter)}.xlsx"
    }

    fun writeToStream(
        transactions: List<Transaction>,
        subscriptions: List<Subscription>,
        outputStream: OutputStream
    ) {
        ZipOutputStream(outputStream, StandardCharsets.UTF_8).use { zip ->
            writeEntry(zip, "[Content_Types].xml", buildContentTypesXml())
            writeEntry(zip, "_rels/.rels", buildRootRelsXml())
            writeEntry(zip, "xl/workbook.xml", buildWorkbookXml())
            writeEntry(zip, "xl/_rels/workbook.xml.rels", buildWorkbookRelsXml())
            writeEntry(zip, "xl/styles.xml", buildStylesXml())
            writeEntry(zip, "xl/worksheets/sheet1.xml", buildTransactionsSheetXml(transactions))
            writeEntry(zip, "xl/worksheets/sheet2.xml", buildSubscriptionsSheetXml(subscriptions))
            writeEntry(zip, "xl/worksheets/sheet3.xml", buildMonthlySummarySheetXml(transactions))
        }
    }

    private fun writeEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(StandardCharsets.UTF_8))
        zip.closeEntry()
    }

    private fun buildContentTypesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
          <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
          <Default Extension="xml" ContentType="application/xml"/>
          <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
          <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
          <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
          <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
          <Override PartName="/xl/worksheets/sheet3.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
        </Types>
    """.trimIndent()

    private fun buildRootRelsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
        </Relationships>
    """.trimIndent()

    private fun buildWorkbookXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
          <sheets>
            <sheet name="Movimientos" sheetId="1" r:id="rId1"/>
            <sheet name="Gastos fijos" sheetId="2" r:id="rId2"/>
            <sheet name="Resumen mensual" sheetId="3" r:id="rId3"/>
          </sheets>
        </workbook>
    """.trimIndent()

    private fun buildWorkbookRelsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
          <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
          <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet3.xml"/>
          <Relationship Id="rId4" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
        </Relationships>
    """.trimIndent()

    /**
     * Styles:
     *  s="0": regular text
     *  s="1": header (bold + subtle gray fill + bottom hairline border)
     *  s="2": numeric amount (#,##0)
     *  s="3": bold numeric total (#,##0;-#,##0;0)
     *  s="4": bold label
     */
    private fun buildStylesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
          <numFmts count="2">
            <numFmt numFmtId="164" formatCode="#,##0"/>
            <numFmt numFmtId="165" formatCode="#,##0;-#,##0;0"/>
          </numFmts>
          <fonts count="2">
            <font><sz val="11"/><name val="Calibri"/></font>
            <font><b/><sz val="11"/><name val="Calibri"/></font>
          </fonts>
          <fills count="3">
            <fill><patternFill patternType="none"/></fill>
            <fill><patternFill patternType="gray125"/></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FFEAECEF"/><bgColor indexed="64"/></patternFill></fill>
          </fills>
          <borders count="2">
            <border><left/><right/><top/><bottom/><diagonal/></border>
            <border><left/><right/><top/><bottom style="thin"><color rgb="FFD0D5DD"/></bottom><diagonal/></border>
          </borders>
          <cellStyleXfs count="1">
            <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
          </cellStyleXfs>
          <cellXfs count="5">
            <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
            <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>
            <xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
            <xf numFmtId="165" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1" applyNumberFormat="1"/>
            <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
          </cellXfs>
        </styleSheet>
    """.trimIndent()

    private fun buildTransactionsSheetXml(transactions: List<Transaction>): String {
        val sb = StringBuilder(4096)
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        sb.append(
            """<cols>""" +
                """<col min="1" max="1" width="13" customWidth="1"/>""" +
                """<col min="2" max="2" width="9" customWidth="1"/>""" +
                """<col min="3" max="3" width="11" customWidth="1"/>""" +
                """<col min="4" max="4" width="34" customWidth="1"/>""" +
                """<col min="5" max="5" width="18" customWidth="1"/>""" +
                """<col min="6" max="6" width="15" customWidth="1"/>""" +
                """<col min="7" max="7" width="10" customWidth="1"/>""" +
                """<col min="8" max="8" width="11" customWidth="1"/>""" +
                """</cols>"""
        )
        sb.append("<sheetData>")

        val headers = listOf("Fecha", "Hora", "Tipo", "Descripción", "Categoría", "Monto", "Moneda", "Ignorado")
        appendHeaderRow(sb, 1, headers)

        transactions.forEachIndexed { idx, tx ->
            val rowNum = idx + 2
            sb.append("""<row r="$rowNum">""")
            appendTextCell(sb, "A$rowNum", tx.date, guardFormula = false)
            appendTextCell(sb, "B$rowNum", tx.time, guardFormula = false)
            appendTextCell(sb, "C$rowNum", tx.type.csvLabel, guardFormula = false)
            appendTextCell(sb, "D$rowNum", tx.description, guardFormula = true)
            appendTextCell(sb, "E$rowNum", tx.category, guardFormula = true)
            appendNumberCell(sb, "F$rowNum", tx.amount, styleId = 2)
            appendTextCell(sb, "G$rowNum", tx.currency, guardFormula = true)
            appendTextCell(sb, "H$rowNum", if (tx.ignored) "Sí" else "", guardFormula = false)
            sb.append("</row>")
        }

        sb.append("</sheetData>")
        val lastRow = (transactions.size + 1).coerceAtLeast(1)
        sb.append("""<autoFilter ref="A1:H$lastRow"/>""")
        sb.append("</worksheet>")
        return sb.toString()
    }

    private fun buildSubscriptionsSheetXml(subscriptions: List<Subscription>): String {
        val sb = StringBuilder(2048)
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        sb.append(
            """<cols>""" +
                """<col min="1" max="1" width="30" customWidth="1"/>""" +
                """<col min="2" max="2" width="18" customWidth="1"/>""" +
                """<col min="3" max="3" width="15" customWidth="1"/>""" +
                """<col min="4" max="4" width="10" customWidth="1"/>""" +
                """<col min="5" max="5" width="13" customWidth="1"/>""" +
                """<col min="6" max="6" width="10" customWidth="1"/>""" +
                """<col min="7" max="7" width="11" customWidth="1"/>""" +
                """<col min="8" max="8" width="14" customWidth="1"/>""" +
                """</cols>"""
        )
        sb.append("<sheetData>")

        val headers = listOf("Descripción", "Categoría", "Monto", "Moneda", "Día del mes", "Hora", "Estado", "Último mes")
        appendHeaderRow(sb, 1, headers)

        subscriptions.forEachIndexed { idx, sub ->
            val rowNum = idx + 2
            sb.append("""<row r="$rowNum">""")
            appendTextCell(sb, "A$rowNum", sub.description, guardFormula = true)
            appendTextCell(sb, "B$rowNum", sub.category, guardFormula = true)
            appendNumberCell(sb, "C$rowNum", sub.amount, styleId = 2)
            appendTextCell(sb, "D$rowNum", sub.currency, guardFormula = true)
            appendNumberCell(sb, "E$rowNum", sub.dayOfMonth.toLong(), styleId = 0)
            appendTextCell(sb, "F$rowNum", sub.billingTime, guardFormula = false)
            appendTextCell(sb, "G$rowNum", if (sub.active) "Activo" else "Pausado", guardFormula = false)
            appendTextCell(sb, "H$rowNum", sub.lastRegisteredMonth.orEmpty(), guardFormula = false)
            sb.append("</row>")
        }

        sb.append("</sheetData>")
        val lastRow = (subscriptions.size + 1).coerceAtLeast(1)
        sb.append("""<autoFilter ref="A1:H$lastRow"/>""")
        sb.append("</worksheet>")
        return sb.toString()
    }

    private fun buildMonthlySummarySheetXml(transactions: List<Transaction>): String {
        val activeTxs = transactions.filterNot { it.ignored }
        val grouped = activeTxs
            .groupBy { it.date.take(7) }
            .toSortedMap(compareByDescending { it })

        val sb = StringBuilder(2048)
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        sb.append(
            """<cols>""" +
                """<col min="1" max="1" width="13" customWidth="1"/>""" +
                """<col min="2" max="2" width="16" customWidth="1"/>""" +
                """<col min="3" max="3" width="16" customWidth="1"/>""" +
                """<col min="4" max="4" width="16" customWidth="1"/>""" +
                """<col min="5" max="5" width="14" customWidth="1"/>""" +
                """</cols>"""
        )
        sb.append("<sheetData>")

        appendHeaderRow(sb, 1, listOf("Mes", "Ingresos", "Gastos", "Balance", "Movimientos"))

        var rowNum = 2
        var totalIncome = 0L
        var totalExpense = 0L
        var totalCount = 0L

        for ((month, list) in grouped) {
            val income = list.filter { it.type == TransactionType.INGRESO }.sumOf { it.amount }
            val expense = list.filter { it.type == TransactionType.GASTO }.sumOf { it.amount }
            val net = income - expense
            totalIncome += income
            totalExpense += expense
            totalCount += list.size

            sb.append("""<row r="$rowNum">""")
            appendTextCell(sb, "A$rowNum", month, guardFormula = false)
            appendNumberCell(sb, "B$rowNum", income, styleId = 2)
            appendNumberCell(sb, "C$rowNum", expense, styleId = 2)
            appendNumberCell(sb, "D$rowNum", net, styleId = 2)
            appendNumberCell(sb, "E$rowNum", list.size.toLong(), styleId = 0)
            sb.append("</row>")
            rowNum++
        }

        if (grouped.isNotEmpty()) {
            sb.append("""<row r="$rowNum">""")
            appendTextCell(sb, "A$rowNum", "Total", styleId = 4, guardFormula = false)
            appendNumberCell(sb, "B$rowNum", totalIncome, styleId = 3)
            appendNumberCell(sb, "C$rowNum", totalExpense, styleId = 3)
            appendNumberCell(sb, "D$rowNum", totalIncome - totalExpense, styleId = 3)
            appendNumberCell(sb, "E$rowNum", totalCount, styleId = 4)
            sb.append("</row>")
        }

        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun appendHeaderRow(sb: StringBuilder, rowNum: Int, headers: List<String>) {
        sb.append("""<row r="$rowNum">""")
        headers.forEachIndexed { idx, title ->
            val col = columnLetter(idx)
            appendTextCell(sb, "$col$rowNum", title, styleId = 1, guardFormula = false)
        }
        sb.append("</row>")
    }

    private fun appendTextCell(
        sb: StringBuilder,
        ref: String,
        rawValue: String,
        styleId: Int = 0,
        guardFormula: Boolean
    ) {
        val cleaned = stripInvalidXmlChars(rawValue)
        val safeValue = if (guardFormula) {
            val trimmedStart = cleaned.trimStart()
            if (trimmedStart.isNotEmpty() && trimmedStart[0] in FORMULA_TRIGGER_CHARS) {
                "'$cleaned"
            } else {
                cleaned
            }
        } else {
            cleaned
        }
        val styleAttr = if (styleId > 0) """ s="$styleId"""" else ""
        sb.append("""<c r="$ref"$styleAttr t="inlineStr"><is><t xml:space="preserve">""")
        appendXmlEscaped(sb, safeValue)
        sb.append("</t></is></c>")
    }

    private fun appendNumberCell(sb: StringBuilder, ref: String, value: Long, styleId: Int = 0) {
        val styleAttr = if (styleId > 0) """ s="$styleId"""" else ""
        sb.append("""<c r="$ref"$styleAttr><v>$value</v></c>""")
    }

    private fun columnLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.append(('A'.code + (n % 26)).toChar())
            n = (n / 26) - 1
        }
        return sb.reverse().toString()
    }

    private fun stripInvalidXmlChars(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val code = ch.code
            val valid = code == 0x9 || code == 0xA || code == 0xD || code >= 0x20
            if (valid) sb.append(ch)
        }
        return sb.toString()
    }

    private fun appendXmlEscaped(sb: StringBuilder, text: String) {
        for (ch in text) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> sb.append(ch)
            }
        }
    }
}
