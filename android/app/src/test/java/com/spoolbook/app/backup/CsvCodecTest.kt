package com.spoolbook.app.backup

import com.spoolbook.app.data.InventorySnapshot
import com.spoolbook.app.domain.FilamentMaterial
import com.spoolbook.app.domain.PrintRecord
import com.spoolbook.app.domain.Spool
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class CsvCodecTest {
    private val now = Instant.parse("2026-12-26T08:00:00Z")

    @Test
    fun roundTripsSpoolsIncludingLabelsQuotesAndCommas() {
        val spool =
            Spool(
                id = "spool-csv-1",
                name = "Matte \"Jet\", Black",
                initialWeightG = 1000.0,
                material = FilamentMaterial.PLA_MATTE,
                color = "#111827",
                brand = "Bambu Lab",
                labels = listOf("Drybox A", "Favorite"),
                purchaseDate = LocalDate.of(2026, 12, 1),
                purchasePrice = 165.5,
                notes = "Line 1, with comma\nLine 2",
                createdAt = now,
                updatedAt = now,
            )
        val print =
            PrintRecord(
                id = "p1",
                spoolId = spool.id,
                projectName = "Case",
                quantity = 1,
                gramsPerItem = 120.0,
                printedAt = now,
                createdAt = now,
                updatedAt = now,
            )

        val csv = CsvCodec.encode(InventorySnapshot(listOf(spool), listOf(print), emptyList()))
        assertTrue(csv.contains(",880,"))

        val parsed = CsvCodec.parse(csv, now = now)
        assertTrue(parsed is CsvParseResult.Valid)
        val restored = (parsed as CsvParseResult.Valid).spools.single()
        assertEquals(spool, restored)
    }

    @Test
    fun importsMinimalUserSpreadsheetWithGeneratedIdsAndCustomMaterials() {
        val simpleCsv =
            """
            name,weight,material,brand,labels,price
            Wood PLA,750,Wood-fill,eSun,Shelf 1; Matte,120
            Exotic,500,PEEK,Stratasys,High Temp | Lab,450.5
            """.trimIndent()
        var counter = 0
        val parsed = CsvCodec.parse(simpleCsv, now = now, newId = { "gen-${++counter}" })
        assertTrue(parsed is CsvParseResult.Valid)
        val spools = (parsed as CsvParseResult.Valid).spools
        assertEquals(2, spools.size)
        assertEquals("gen-1", spools[0].id)
        assertEquals(FilamentMaterial.WOOD_FILL, spools[0].material)
        assertEquals(listOf("Shelf 1", "Matte"), spools[0].labels)
        assertEquals(120.0, spools[0].purchasePrice!!, 0.0)

        assertEquals("gen-2", spools[1].id)
        assertEquals(FilamentMaterial.OTHER, spools[1].material)
        assertEquals("PEEK", spools[1].customMaterial)
        assertEquals(listOf("High Temp", "Lab"), spools[1].labels)
    }

    @Test
    fun rejectsMissingRequiredHeadersAndInvalidColor() {
        assertTrue(CsvCodec.parse("brand,price\neSun,100") is CsvParseResult.Invalid)
        assertTrue(CsvCodec.parse("name,initialWeightG,color\nPLA,1000,blue") is CsvParseResult.Invalid)
    }
}
