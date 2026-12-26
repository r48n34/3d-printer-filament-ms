package com.spoolbook.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class InventoryTest {
    private val created = Instant.parse("2026-01-01T00:00:00Z")

    private fun spool(
        id: String,
        initial: Double = 1000.0,
        material: FilamentMaterial? = FilamentMaterial.PLA,
        name: String = "Filament $id",
        brand: String? = null,
        archivedAt: Instant? = null,
        createdAt: Instant = created,
    ) = Spool(
        id = id,
        name = name,
        initialWeightG = initial,
        material = material,
        brand = brand,
        archivedAt = archivedAt,
        createdAt = createdAt,
        updatedAt = createdAt,
    )

    @Test
    fun summaryUsesActiveSpoolsOnlyAndKeepsPercentInRange() {
        val active = spool("a", initial = 1000.0)
        val archived = spool("b", initial = 500.0, archivedAt = created)
        val low = spool("c", initial = 600.0)
        val ledgers =
            mapOf(
                active.id to SpoolLedger(active.id, emptyList(), 800.0, 0.0, 0, 0, null),
                archived.id to SpoolLedger(archived.id, emptyList(), 100.0, 0.0, 0, 0, null),
                low.id to SpoolLedger(low.id, emptyList(), 100.0, 0.0, 0, 0, null),
            )
        val summary = summarizeInventory(listOf(active, archived, low), ledgers)
        assertEquals(2, summary.activeCount)
        assertEquals(1, summary.archivedCount)
        assertEquals(900.0, summary.totalRemainingG, 0.0)
        assertEquals(1600.0, summary.totalStartingG, 0.0)
        assertEquals(56.25, summary.stockPercent, 0.0)

        val widget = buildWidgetSummary(listOf(active, archived, low), ledgers)
        assertEquals(900.0, widget.remainingG, 0.0)
        assertEquals(2, widget.activeCount)
        assertEquals(1, widget.lowStockCount)
        assertEquals("1 low stock", widget.lowStockLabel)
        assertEquals(56.25, widget.stockPercent, 0.0)
        assertEquals(listOf("c", "a"), widget.spools.map { it.id })
        assertTrue(widget.spools.first().lowStock)
        assertEquals(100.0, widget.spools.first().remainingG, 0.0)
        assertEquals(100.0 / 6.0, widget.spools.first().percent, 0.0001)
        assertFalse(widget.spools.last().lowStock)

        val empty = buildWidgetSummary(emptyList(), emptyMap())
        assertEquals(0, empty.activeCount)
        assertEquals("Stock healthy", empty.lowStockLabel)
        assertTrue(empty.spools.isEmpty())
    }

    @Test
    fun stockStatusCoversArchivedBelowZeroLowAndHealthy() {
        val spool = spool("x")
        assertEquals(StockStatus.ARCHIVED, spool.copy(archivedAt = created).stockStatus(2000.0))
        assertEquals(StockStatus.BELOW_ZERO, spool.stockStatus(-1.0))
        assertEquals(StockStatus.RUNNING_LOW, spool.stockStatus(199.9))
        assertEquals(StockStatus.IN_STOCK, spool.stockStatus(200.0))
        assertEquals("Below zero", stockStatusLabel(StockStatus.BELOW_ZERO))
    }

    @Test
    fun spoolFiltersMatchNameBrandMaterialStatusAndOrder() {
        val older =
            spool("old", material = FilamentMaterial.PLA, name = "Sunrise", brand = "Prusament", createdAt = created.minusSeconds(60))
        val newer = spool("new", material = FilamentMaterial.PETG, name = "Night", brand = "Overture", createdAt = created)
        val custom = spool("custom", material = FilamentMaterial.OTHER, name = "Nylon CF").copy(customMaterial = "Carbon PA")
        val archived = spool("archived", archivedAt = created)
        val all = listOf(older, newer, custom, archived)

        // Newer createdAt first; equal timestamps break ties by descending id.
        assertEquals(listOf("new", "custom", "old"), filterSpools(all, FilamentFilter()).map { it.id })
        assertEquals(
            listOf("new", "custom", "archived", "old"),
            filterSpools(all, FilamentFilter(status = SpoolStatusFilter.ALL)).map { it.id },
        )
        assertEquals(listOf("archived"), filterSpools(all, FilamentFilter(status = SpoolStatusFilter.ARCHIVED)).map { it.id })
        assertEquals(
            listOf("custom"),
            filterSpools(all, FilamentFilter(status = SpoolStatusFilter.ALL, search = "  carbon ")).map { it.id },
        )
        assertEquals(listOf("old"), filterSpools(all, FilamentFilter(status = SpoolStatusFilter.ALL, search = "prusa")).map { it.id })
        assertEquals(listOf("new"), filterSpools(all, FilamentFilter(material = FilamentMaterial.PETG)).map { it.id })
    }

    @Test
    fun historyFiltersTypeSpoolSearchAndInclusiveLocalDates() {
        val p1 =
            PrintRecord(
                "p1",
                "s1",
                "Calibration cube",
                2,
                10.0,
                Instant.parse("2026-02-01T10:00:00Z"),
                createdAt = created,
                updatedAt = created,
            ).toActivity()
        val p2 =
            PrintRecord(
                "p2",
                "s2",
                "Vase",
                1,
                50.0,
                Instant.parse("2026-02-03T10:00:00Z"),
                createdAt = created,
                updatedAt = created,
            ).toActivity()
        val a1 =
            AdjustmentRecord(
                "a1",
                "s1",
                AdjustmentKind.ADD,
                30.0,
                "Refill",
                Instant.parse("2026-02-02T10:00:00Z"),
                createdAt = created,
                updatedAt = created,
            ).toActivity()
        val all = listOf(p1, a1, p2)
        val zone = ZoneOffset.UTC
        assertEquals(listOf("p2", "a1", "p1"), filterHistory(all, HistoryFilter(), zone).map { it.id })
        assertEquals(listOf("a1"), filterHistory(all, HistoryFilter(type = EntryType.ADJUSTMENT), zone).map { it.id })
        assertEquals(listOf("p2"), filterHistory(all, HistoryFilter(search = " va "), zone).map { it.id })
        assertEquals(listOf("a1", "p1"), filterHistory(all, HistoryFilter(spoolId = "s1"), zone).map { it.id })
        assertEquals(
            listOf("p2", "a1"),
            filterHistory(all, HistoryFilter(fromDate = LocalDate.of(2026, 2, 2), toDate = LocalDate.of(2026, 2, 3)), zone).map { it.id },
        )
        assertTrue(filterHistory(all, HistoryFilter(search = "refill"), zone).any { it.id == "a1" })
        assertFalse(filterHistory(all, HistoryFilter(search = "vase"), zone).any { it.id == "p2" && it.type == EntryType.ADJUSTMENT })
    }

    @Test
    fun extractUniqueBrandsDeduplicatesCaseInsensitivelyAndSorts() {
        val spools =
            listOf(
                spool("1", brand = "  Polymaker "),
                spool("2", brand = "bambu lab"),
                spool("3", brand = "Bambu Lab", archivedAt = created),
                spool("4", brand = "   "),
                spool("5", brand = null),
                spool("6", brand = "eSun"),
            )
        assertEquals(listOf("bambu lab", "eSun", "Polymaker"), extractUniqueBrands(spools))
    }

    @Test
    fun extractUniqueLabelsAndFilterByLabelWorkCaseInsensitively() {
        val s1 = spool("1").copy(labels = listOf(" Drybox A ", "Favorite"))
        val s2 = spool("2", archivedAt = created).copy(labels = listOf("favorite", "AMS 1"))
        assertEquals(listOf("AMS 1", "Drybox A", "Favorite"), extractUniqueLabels(listOf(s1, s2)))
        assertEquals(
            listOf("1"),
            filterSpools(listOf(s1, s2), FilamentFilter(search = "drybox")).map { it.id },
        )
        assertEquals(
            listOf("2", "1"),
            filterSpools(
                listOf(s1, s2),
                FilamentFilter(label = "FAVORITE", status = SpoolStatusFilter.ALL),
            ).map { it.id },
        )
        assertEquals(
            listOf("1"),
            filterSpools(listOf(s1, s2), FilamentFilter(label = "drybox a")).map { it.id },
        )
    }
}
