package com.platitalk.app.data.csv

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
import java.time.LocalDateTime

class CsvExporterImporterTest {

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
    fun `exporter includes UTF-8 BOM, exact headers, emojis, accents, and quotes commas`() {
        val exporter = CsvExporter()
        val csv = exporter.buildCsvString(
            listOf(
                Transaction(date = "2026-12-13", time = "12:00", type = TransactionType.GASTO, description = "Gasolina", category = "Transporte", amount = 16000),
                Transaction(date = "2026-12-12", time = "14:39", type = TransactionType.INGRESO, description = "Subsidio, caja", category = "Subsidios", amount = 117000),
                Transaction(date = "2026-12-12", time = "12:56", type = TransactionType.GASTO, description = "Pan", category = "🍞", amount = 4500, ignored = true)
            )
        )

        assertTrue(csv.startsWith(CsvExporter.UTF8_BOM))
        assertTrue(csv.contains("Fecha,Hora,Tipo,Descripción,Categoría,Monto,Moneda,Ignorado"))
        assertTrue(csv.contains("2026-12-12,14:39,Ingreso,\"Subsidio, caja\",Subsidios,117000,COP,"))
        assertTrue(csv.contains("2026-12-12,12:56,Gasto,Pan,🍞,4500,COP,Sí"))
    }

    @Test
    fun `default filename matches platitalk-YYYY-MM-DD-HHmm csv`() {
        val name = CsvExporter.defaultFileName(LocalDateTime.of(2026, 12, 13, 9, 5))
        assertEquals("platitalk-2026-12-13-0905.csv", name)
    }

    @Test
    fun `importer parses quoted fields, maps ignored variants, and skips duplicates`() = runTest {
        val repo = FakeTxRepo()
        val importer = CsvImporter(repo)
        val csv = "\uFEFFFecha,Hora,Tipo,Descripción,Categoría,Monto,Moneda,Ignorado\n" +
            "2026-12-13,12:00,Gasto,Gasolina,Transporte,16000,COP,\n" +
            "2026-12-12,14:39,Ingreso,\"Subsidio, compensación\",Subsidios,117000,COP,Si\n" +
            "2026-12-12,12:56,Gasto,Pan,🍞,4500,COP,true\n" +
            "2026-12-12,09:52,Gasto,Suscripción de torbox,Suscripciones,10595,COP,1\n"

        val first = importer.importFromString(csv)
        assertEquals(4, first.importedCount)
        assertEquals(0, first.skippedDuplicates)
        assertFalse(repo.items[0].ignored)
        assertTrue(repo.items[1].ignored)
        assertEquals("Subsidio, compensación", repo.items[1].description)
        assertEquals(TransactionType.INGRESO, repo.items[1].type)
        assertEquals("🍞", repo.items[2].category)
        assertTrue(repo.items[2].ignored)
        assertTrue(repo.items[3].ignored)

        // Second import skips all 4 duplicates
        val second = importer.importFromString(csv)
        assertEquals(0, second.importedCount)
        assertEquals(4, second.skippedDuplicates)
    }

    @Test
    fun `exporter guards against CSV formula injection and importer restores clean values`() = runTest {
        val exporter = CsvExporter()
        val repo = FakeTxRepo()
        val importer = CsvImporter(repo)

        val csv = exporter.buildCsvString(
            listOf(
                Transaction(
                    date = "2026-12-13",
                    time = "10:15",
                    type = TransactionType.GASTO,
                    description = "=HYPERLINK(\"http://evil\")",
                    category = "+Extra",
                    amount = 9000
                )
            )
        )

        assertTrue(csv.contains("\"'=HYPERLINK(\"\"http://evil\"\")\""))
        assertTrue(csv.contains("'+Extra"))

        val res = importer.importFromString(csv)
        assertEquals(1, res.importedCount)
        assertEquals("=HYPERLINK(\"http://evil\")", repo.items[0].description)
        assertEquals("+Extra", repo.items[0].category)
    }

    @Test
    fun `importer rejects invalid calendar dates and normalizes invalid times`() = runTest {
        val repo = FakeTxRepo()
        val importer = CsvImporter(repo)
        val csv = "Fecha,Hora,Tipo,Descripción,Categoría,Monto,Moneda,Ignorado\n" +
            "2026-02-30,12:00,Gasto,Fecha inválida,General,5000,COP,\n" +
            "2026-12-13,99:99,Gasto,Hora inválida,General,5000,COP,\n"

        val res = importer.importFromString(csv)
        assertEquals(1, res.importedCount)
        assertEquals(1, res.skippedInvalid)
        assertEquals("00:00", repo.items[0].time)
    }
}
