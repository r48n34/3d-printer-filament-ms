package com.spoolbook.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.util.Locale

class AnalyticsTest {
    private val now = Instant.parse("2026-12-20T12:00:00Z")
    private val zone = ZoneOffset.UTC

    private val spools =
        listOf(
            Spool(
                id = "s1",
                name = "Matte Black PLA",
                initialWeightG = 1000.0,
                material = FilamentMaterial.PLA_MATTE,
                brand = "Bambu Lab",
                purchaseDate = LocalDate.of(2026, 12, 1),
                purchasePrice = 150.0,
                createdAt = Instant.parse("2026-12-01T00:00:00Z"),
                updatedAt = Instant.parse("2026-12-01T00:00:00Z"),
            ),
            Spool(
                id = "s2",
                name = "Clear PETG",
                initialWeightG = 500.0,
                material = FilamentMaterial.PETG,
                brand = "eSun",
                purchaseDate = LocalDate.of(2026, 8, 10),
                purchasePrice = 100.0,
                createdAt = Instant.parse("2026-08-10T00:00:00Z"),
                updatedAt = Instant.parse("2026-08-10T00:00:00Z"),
            ),
            Spool(
                id = "s3",
                name = "Mystery TPU",
                initialWeightG = 500.0,
                material = FilamentMaterial.TPU,
                createdAt = Instant.parse("2026-11-01T00:00:00Z"),
                updatedAt = Instant.parse("2026-11-01T00:00:00Z"),
            ),
        )

    private val prints =
        listOf(
            PrintRecord(
                id = "p1",
                spoolId = "s1",
                projectName = "Desk Tray",
                quantity = 2,
                gramsPerItem = 50.0,
                printedAt = Instant.parse("2026-12-10T09:00:00Z"),
                createdAt = Instant.parse("2026-12-10T09:00:00Z"),
                updatedAt = Instant.parse("2026-12-10T09:00:00Z"),
            ),
            PrintRecord(
                id = "p2",
                spoolId = "s2",
                projectName = "Desk Tray",
                quantity = 1,
                gramsPerItem = 100.0,
                printedAt = Instant.parse("2026-09-15T09:00:00Z"),
                createdAt = Instant.parse("2026-09-15T09:00:00Z"),
                updatedAt = Instant.parse("2026-09-15T09:00:00Z"),
            ),
            PrintRecord(
                id = "p3",
                spoolId = "s3",
                projectName = "Bumper",
                quantity = 4,
                gramsPerItem = 10.0,
                printedAt = Instant.parse("2026-12-15T09:00:00Z"),
                createdAt = Instant.parse("2026-12-15T09:00:00Z"),
                updatedAt = Instant.parse("2026-12-15T09:00:00Z"),
            ),
        )

    @Test
    fun computesUsageCostSpendAndBreakdownsForAllTime() {
        val ledgers = buildLedgers(spools, prints, emptyList())
        val result =
            computeInventoryAnalytics(
                spools = spools,
                prints = prints,
                ledgers = ledgers,
                range = AnalyticsRange.ALL,
                now = now,
                zone = zone,
                locale = Locale.US,
            )

        assertEquals(240.0, result.totalUsedG, 0.0)
        assertEquals(3, result.printCount)
        assertEquals(7, result.totalItemsPrinted)
        assertEquals(80.0, result.avgGramsPerPrint, 0.0)
        assertEquals(35.0, result.estimatedPrintCost, 0.0)
        assertEquals(2, result.pricedPrintCount)
        assertEquals(1, result.unpricedPrintCount)
        assertEquals(250.0, result.totalInventorySpend, 0.0)
        assertEquals(2, result.pricedSpoolCount)
        assertEquals(166.67, result.avgPricePerKg!!, 0.0)
        assertEquals(3, result.activeSpoolCount)
        assertEquals(1760.0, result.totalRemainingG, 0.0)

        assertEquals(listOf(YearMonth.of(2026, 9), YearMonth.of(2026, 12)), result.monthly.map { it.yearMonth })
        assertEquals("PLA Matte", result.materials[0].material)
        assertEquals(150.0, result.materials[0].avgPricePerKg!!, 0.0)
        assertEquals("PETG", result.materials[1].material)
        assertEquals(200.0, result.materials[1].avgPricePerKg!!, 0.0)
        assertEquals(listOf("Bambu Lab", "eSun", "Unbranded"), result.brands.map { it.brand })
        assertEquals("Desk Tray", result.topProjects.first().projectName)
        assertEquals(200.0, result.topProjects.first().usedG, 0.0)
        assertTrue(result.topProjects.first().hasPricedPrints)
    }

    @Test
    fun filtersByThirtyDayRange() {
        val ledgers = buildLedgers(spools, prints, emptyList())
        val result =
            computeInventoryAnalytics(
                spools = spools,
                prints = prints,
                ledgers = ledgers,
                range = AnalyticsRange.DAYS_30,
                now = now,
                zone = zone,
                locale = Locale.US,
            )

        assertEquals(140.0, result.totalUsedG, 0.0)
        assertEquals(2, result.printCount)
        assertEquals(15.0, result.estimatedPrintCost, 0.0)
        assertEquals(150.0, result.totalInventorySpend, 0.0)
        assertEquals(1, result.pricedSpoolCount)
    }

    @Test
    fun countsMultiSpoolAmsPrintAsOneRunWhileSummingWeightsAndCosts() {
        val amsPrints =
            listOf(
                PrintRecord(
                    id = "ams-r1",
                    spoolId = "s1",
                    projectName = "Color Sign",
                    quantity = 2,
                    gramsPerItem = 25.0,
                    printedAt = Instant.parse("2026-12-18T10:00:00Z"),
                    createdAt = Instant.parse("2026-12-18T10:00:00Z"),
                    updatedAt = Instant.parse("2026-12-18T10:00:00Z"),
                    amsPrintId = "batch-1",
                ),
                PrintRecord(
                    id = "ams-r2",
                    spoolId = "s2",
                    projectName = "Color Sign",
                    quantity = 2,
                    gramsPerItem = 15.0,
                    printedAt = Instant.parse("2026-12-18T10:00:00Z"),
                    createdAt = Instant.parse("2026-12-18T10:00:00Z"),
                    updatedAt = Instant.parse("2026-12-18T10:00:00Z"),
                    amsPrintId = "batch-1",
                ),
            )
        val ledgers = buildLedgers(spools, amsPrints, emptyList())
        val result =
            computeInventoryAnalytics(
                spools = spools,
                prints = amsPrints,
                ledgers = ledgers,
                range = AnalyticsRange.ALL,
                now = now,
                zone = zone,
                locale = Locale.US,
            )
        assertEquals(1, result.printCount)
        assertEquals(2, result.totalItemsPrinted)
        assertEquals(80.0, result.totalUsedG, 0.0)
        assertEquals(13.5, result.estimatedPrintCost, 0.0)
        assertEquals(1, result.topProjects.first().printCount)
        assertEquals(2, result.topProjects.first().itemCount)
    }
}
