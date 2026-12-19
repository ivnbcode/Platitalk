package com.platitalk.app.data.spreadsheet

import com.platitalk.app.data.csv.CsvImporter
import com.platitalk.app.domain.model.Subscription
import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.TransactionType
import com.platitalk.app.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.time.LocalDateTime
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class XlsxSpreadsheetTest {

    private class FakeTxRepo : TransactionRepository {
        val items = mutableListOf<Transaction>()
        override fun observeAll(): Flow<List<Transaction>> = MutableStateFlow(items)
        override fun observeDistinctCategories(): Flow<List<String>> = MutableStateFlow(items.map { it.category }.distinct())
        override suspend fun getAllSnapshot(): List<Transaction> = items.toList()
        override suspend fun getById(id: Long): Transaction? = items.firstOrNull { it.id == id }
        override suspend fun countByDate(date: String): Int = items.count { it.date == date }
        override suspend fun existsDuplicate(date: String, time: String, amount: Long, description: String): Boolean =
            items.any {
                it.date == date && it.time == time && it.amount == amount &&
                    it.description.trim().equals(description.trim(), ignoreCase = true)
            }
        override suspend fun insert(transaction: Transaction): Long {
            items += transaction
            return items.size.toLong()
        }
        override suspend fun insertAll(transactions: List<Transaction>): List<Long> {
            items += transactions
            return transactions.indices.map { it.toLong() + 1 }
        }
        override suspend fun update(transaction: Transaction) {}
        override suspend fun delete(transaction: Transaction) { items.remove(transaction) }
        override suspend fun deleteById(id: Long) { items.removeIf { it.id == id } }
    }

    @Test
    fun `exporter creates valid 3-sheet xlsx and importer round-trips accents, emojis, and formula guards`() = runTest {
        val exporter = XlsxExporter()
        val repo = FakeTxRepo()
        val importer = XlsxImporter(repo)

        val txs = listOf(
            Transaction(date = "2026-12-13", time = "12:00", type = TransactionType.GASTO, description = "Gasolina", category = "Transporte", amount = 16000),
            Transaction(date = "2026-12-12", time = "14:39", type = TransactionType.INGRESO, description = "+Bono & premio", category = "Ingresos", amount = 117000),
            Transaction(date = "2026-12-12", time = "12:56", type = TransactionType.GASTO, description = "Panadería", category = "🍞", amount = 4500, ignored = true)
        )
        val subs = listOf(
            Subscription(id = 1L, description = "Internet fibra", category = "Servicios", amount = 85000, dayOfMonth = 10)
        )

        val out = ByteArrayOutputStream()
        exporter.writeToStream(txs, subs, out)
        val xlsxBytes = out.toByteArray()

        // Verify ZIP entries for all 3 sheets
        val entryNames = mutableSetOf<String>()
        ZipInputStream(ByteArrayInputStream(xlsxBytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                entryNames += entry.name
                zis.closeEntry()
            }
        }
        assertTrue("[Content_Types].xml" in entryNames)
        assertTrue("xl/workbook.xml" in entryNames)
        assertTrue("xl/worksheets/sheet1.xml" in entryNames)
        assertTrue("xl/worksheets/sheet2.xml" in entryNames)
        assertTrue("xl/worksheets/sheet3.xml" in entryNames)

        // First import
        val result = importer.importFromBytes(xlsxBytes)
        assertEquals("Excel (.xlsx)", result.formatLabel)
        assertEquals(3, result.importedCount)
        assertEquals(0, result.skippedDuplicates)
        assertEquals(0, result.skippedInvalid)

        assertEquals("Gasolina", repo.items[0].description)
        assertEquals("+Bono & premio", repo.items[1].description) // formula guard cleanly stripped on re-import
        assertEquals(TransactionType.INGRESO, repo.items[1].type)
        assertEquals("🍞", repo.items[2].category)
        assertTrue(repo.items[2].ignored)
        assertFalse(repo.items[0].ignored)

        // Second import skips all duplicates
        val second = importer.importFromBytes(xlsxBytes)
        assertEquals(0, second.importedCount)
        assertEquals(3, second.skippedDuplicates)
    }

    @Test
    fun `importer parses Excel sharedStrings, serial dates, and fractional times`() = runTest {
        val repo = FakeTxRepo()
        val importer = XlsxImporter(repo)

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos, StandardCharsets.UTF_8).use { zip ->
            fun add(name: String, xml: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(xml.toByteArray(StandardCharsets.UTF_8))
                zip.closeEntry()
            }
            add(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="Movimientos" sheetId="1" r:id="rId1"/></sheets></workbook>"""
            )
            add(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Target="worksheets/sheet1.xml"/></Relationships>"""
            )
            add(
                "xl/sharedStrings.xml",
                """<?xml version="1.0" encoding="UTF-8"?><sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><si><t>Fecha</t></si><si><t>Hora</t></si><si><t>Tipo</t></si><si><t>Descripción</t></si><si><t>Categoría</t></si><si><t>Monto</t></si><si><t>Moneda</t></si><si><t>Ignorado</t></si><si><t>Gasto</t></si><si><t>Almuerzo ejecutivo</t></si><si><t>Comida</t></si><si><t>COP</t></si></sst>"""
            )
            // Serial 46369 = 2026-12-13 (days from 1899-12-30), 0.5625 = 13:30
            add(
                "xl/worksheets/sheet1.xml",
                """<?xml version="1.0" encoding="UTF-8"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>
                    <row r="1"><c r="A1" t="s"><v>0</v></c><c r="B1" t="s"><v>1</v></c><c r="C1" t="s"><v>2</v></c><c r="D1" t="s"><v>3</v></c><c r="E1" t="s"><v>4</v></c><c r="F1" t="s"><v>5</v></c><c r="G1" t="s"><v>6</v></c><c r="H1" t="s"><v>7</v></c></row>
                    <row r="2"><c r="A2"><v>46369</v></c><c r="B2"><v>0.5625</v></c><c r="C2" t="s"><v>8</v></c><c r="D2" t="s"><v>9</v></c><c r="E2" t="s"><v>10</v></c><c r="F2"><v>18500.0</v></c><c r="G2" t="s"><v>11</v></c></row>
                </sheetData></worksheet>"""
            )
        }

        val res = importer.importFromBytes(baos.toByteArray())
        assertEquals(1, res.importedCount)
        assertEquals("2026-12-13", repo.items[0].date)
        assertEquals("13:30", repo.items[0].time)
        assertEquals("Almuerzo ejecutivo", repo.items[0].description)
        assertEquals(18500L, repo.items[0].amount)
    }

    @Test
    fun `SpreadsheetImporter auto-detects both xlsx and csv streams`() = runTest {
        val repo = FakeTxRepo()
        val xlsxExporter = XlsxExporter()
        val xlsxImporter = XlsxImporter(repo)
        val csvImporter = CsvImporter(repo)
        val unified = SpreadsheetImporter(xlsxImporter, csvImporter)

        val xlsxOut = ByteArrayOutputStream()
        xlsxExporter.writeToStream(
            transactions = listOf(
                Transaction(date = "2026-12-13", time = "08:00", type = TransactionType.GASTO, description = "Café", category = "Comida", amount = 5000)
            ),
            subscriptions = emptyList(),
            outputStream = xlsxOut
        )

        val r1 = unified.importFromStream(ByteArrayInputStream(xlsxOut.toByteArray()))
        assertEquals("Excel (.xlsx)", r1.formatLabel)
        assertEquals(1, r1.importedCount)

        val csvBytes = "Fecha,Hora,Tipo,Descripción,Categoría,Monto,Moneda,Ignorado\n2026-12-14,09:15,Ingreso,Freelance,Trabajo,250000,COP,\n"
            .toByteArray(StandardCharsets.UTF_8)
        val r2 = unified.importFromStream(ByteArrayInputStream(csvBytes))
        assertEquals("CSV", r2.formatLabel)
        assertEquals(1, r2.importedCount)
        assertEquals(2, repo.items.size)
    }

    @Test
    fun `default xlsx filename matches platitalk-YYYY-MM-DD-HHmm xlsx`() {
        assertEquals(
            "platitalk-2026-12-19-1405.xlsx",
            XlsxExporter.defaultFileName(LocalDateTime.of(2026, 12, 19, 14, 5))
        )
    }
}
