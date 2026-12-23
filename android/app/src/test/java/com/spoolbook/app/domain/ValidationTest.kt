package com.spoolbook.app.domain

import com.spoolbook.app.data.InventorySnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class ValidationTest {
    private val now = Instant.parse("2026-01-01T00:00:00Z")
    private val spool =
        Spool(
            id = "s1",
            name = "PLA",
            initialWeightG = 1000.0,
            createdAt = now,
            updatedAt = now,
        )

    private fun print(
        id: String = "p1",
        grams: Double = 10.0,
        quantity: Int = 1,
        at: Instant = now,
    ) = PrintRecord(id, "s1", "Part", quantity, grams, at, createdAt = at, updatedAt = at)

    @Test
    fun domainRejectsDerivedOverflowInsteadOfStoringIt() {
        assertNotNull(spool.copy(initialWeightG = Double.POSITIVE_INFINITY).validationError())
        assertNotNull(spool.copy(initialWeightG = 1e300).validationError())
        assertNotNull(print(quantity = Int.MAX_VALUE).validationError())
        assertNotNull(print(grams = 2e300).validationError())
        assertNull(spool.validationError())
        assertNull(print(quantity = 4, grams = 13.5).validationError())
    }

    @Test
    fun adjustmentsUseKindSpecificLowerBounds() {
        fun adjustment(
            kind: AdjustmentKind,
            amount: Double,
        ) = AdjustmentRecord(
            id = "a1",
            spoolId = "s1",
            kind = kind,
            amountG = amount,
            reason = "Count",
            adjustedAt = now,
            createdAt = now,
            updatedAt = now,
        )
        assertNull(adjustment(AdjustmentKind.SET, 0.0).validationError())
        assertNotNull(adjustment(AdjustmentKind.REMOVE, 0.0).validationError())
        assertNotNull(adjustment(AdjustmentKind.ADD, -1.0).validationError())
        assertNotNull(adjustment(AdjustmentKind.ADD, Double.NaN).validationError())
    }

    @Test
    fun snapshotsRejectDuplicateIdsMissingSpoolsAndInvalidRows() {
        assertNotNull(InventorySnapshot(listOf(spool, spool), emptyList(), emptyList()).validationError())
        assertNotNull(InventorySnapshot(listOf(spool), listOf(print().copy(spoolId = "missing")), emptyList()).validationError())
        assertNotNull(InventorySnapshot(emptyList(), listOf(print()), emptyList()).validationError())
        assertNull(InventorySnapshot(listOf(spool), listOf(print()), emptyList()).validationError())
    }

    @Test
    fun bulkLedgersMatchIndividualLedgersAndPreserveTieBreaking() {
        val second = spool.copy(id = "s2", name = "PETG", initialWeightG = 500.0)
        val first = print("a", grams = 22.0, quantity = 3)
        val tied = print("b", grams = 4.0)
        val adjustments =
            listOf(
                AdjustmentRecord("c", "s1", AdjustmentKind.ADD, 10.0, "Refill", now.plusSeconds(5), createdAt = now, updatedAt = now),
                AdjustmentRecord(
                    "d",
                    "s1",
                    AdjustmentKind.SET,
                    100.0,
                    "Count",
                    now.plusSeconds(5),
                    createdAt = now.plusSeconds(1),
                    updatedAt = now,
                ),
            )
        val prints = listOf(first, tied, print("e", grams = 20.0, at = now.plusSeconds(10)).copy(spoolId = "s2"))
        val bulk = buildLedgers(listOf(spool, second), prints, adjustments)
        assertEquals(buildLedger(spool, prints, adjustments), bulk.getValue("s1"))
        assertEquals(buildLedger(second, prints, adjustments), bulk.getValue("s2"))
        assertEquals(listOf("a", "b", "c", "d"), bulk.getValue("s1").entries.map { it.activity.id })
    }

    @Test
    fun historyRejectsContradictoryRanges() {
        val item = print().toActivity()
        val error =
            runCatching {
                filterHistory(
                    listOf(item),
                    HistoryFilter(fromDate = LocalDate.of(2026, 2, 1), toDate = LocalDate.of(2026, 1, 1)),
                    ZoneOffset.UTC,
                )
            }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun nonFiniteValuesAreDisplayedAsUnavailable() {
        assertEquals("—", formatGramsCompact(Double.POSITIVE_INFINITY))
        assertEquals("—", formatGramsCompact(Double.NaN))
        assertEquals("—", formatMoney(Double.NEGATIVE_INFINITY, "HKD"))
    }
}
