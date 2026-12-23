package com.spoolbook.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class FilamentMathTest {
    private val base = Instant.parse("2026-01-01T00:00:00Z")
    private val spool =
        Spool(
            id = "spool-1",
            name = "Copper PLA",
            initialWeightG = 100.0,
            material = FilamentMaterial.PLA,
            createdAt = base,
            updatedAt = base,
        )

    private fun print(
        id: String = "print-1",
        quantity: Int = 2,
        grams: Double = 13.0,
        printedAt: Instant = Instant.parse("2026-01-01T10:00:00Z"),
        createdAt: Instant = printedAt,
    ) = PrintRecord(id, spool.id, "Apple", quantity, grams, printedAt, createdAt = createdAt, updatedAt = createdAt)

    private fun adjustment(
        id: String = "adjustment-1",
        kind: AdjustmentKind = AdjustmentKind.ADD,
        amount: Double = 10.0,
        adjustedAt: Instant = Instant.parse("2026-01-01T11:00:00Z"),
        createdAt: Instant = adjustedAt,
    ) = AdjustmentRecord(id, spool.id, kind, amount, "Sample refill", adjustedAt, createdAt = createdAt, updatedAt = createdAt)

    @Test
    fun printDeductsQuantityTimesGramsPerItem() {
        val record = print()
        assertEquals(26.0, printTotalG(record), 0.0)
        assertEquals(74.0, calculateBalance(spool, listOf(record), emptyList()), 0.0)
    }

    @Test
    fun costUsesSpoolPriceAndStartingWeight() {
        val record = print()
        val priced = spool.copy(initialWeightG = 1000.0, purchasePrice = 200.0)
        assertEquals(5.2, estimatedPrintCost(record, priced)!!, 0.0)
        assertNull(estimatedPrintCost(record, priced.copy(purchasePrice = null)))
    }

    @Test
    fun addRemoveAndSetAdjustmentsApplyChronologically() {
        val prints =
            listOf(
                print(id = "first", quantity = 1, grams = 10.0),
                print(
                    id = "last",
                    quantity = 1,
                    grams = 5.0,
                    printedAt = Instant.parse("2026-01-03T10:00:00Z"),
                ),
            )
        val adjustments =
            listOf(
                adjustment(
                    id = "set",
                    kind = AdjustmentKind.SET,
                    amount = 50.0,
                    adjustedAt = Instant.parse("2026-01-02T10:00:00Z"),
                ),
                adjustment(
                    id = "add",
                    kind = AdjustmentKind.ADD,
                    amount = 2.5,
                    adjustedAt = Instant.parse("2026-01-04T10:00:00Z"),
                ),
                adjustment(
                    id = "remove",
                    kind = AdjustmentKind.REMOVE,
                    amount = 1.25,
                    adjustedAt = Instant.parse("2026-01-05T10:00:00Z"),
                ),
            )
        assertEquals(46.25, calculateBalance(spool, prints, adjustments), 0.0)

        val ledger = buildLedger(spool, prints, adjustments)
        assertEquals(5, ledger.entries.size)
        // At the moment of the set, 90 g remains; resetting to 50 g is a -40 g correction.
        assertEquals(-40.0, ledger.entries.first { it.activity.id == "set" }.effectG, 0.0)
        assertEquals(50.0, ledger.entries.first { it.activity.id == "set" }.runningBalanceG, 0.0)
        assertEquals(15.0, ledger.totalPrintedG, 0.0)
        assertEquals(2, ledger.printCount)
        assertEquals(3, ledger.adjustmentCount)
    }

    @Test
    fun equalOccurrenceTimesUseCreatedAtThenId() {
        val sameTime = Instant.parse("2026-01-01T12:00:00Z")
        val entries =
            buildActivities(
                listOf(print(id = "z-print", printedAt = Instant.parse("2026-01-01T10:00:00Z"), createdAt = sameTime)),
                listOf(adjustment(id = "a-adjustment", adjustedAt = Instant.parse("2026-01-01T10:00:00Z"), createdAt = sameTime)),
            ).sortedWith(activityChronologicalOrder)
        assertEquals(listOf("a-adjustment", "z-print"), entries.map { it.id })
    }

    @Test
    fun negativeBalanceIsAllowedAndRoundedToTwoPlaces() {
        val record = print(quantity = 1, grams = 120.0)
        assertEquals(-20.0, calculateBalance(spool, listOf(record), emptyList()), 0.0)
        assertEquals(0.3, roundTo(0.1 + 0.2, 2), 0.0)
        // Like JavaScript Math.round, ties are rounded toward positive infinity.
        assertEquals(2.0, roundTo(1.5, 0), 0.0)
        assertEquals(-1.0, roundTo(-1.5, 0), 0.0)
    }

    @Test
    fun ledgerCostIsKnownOnlyWhenEveryPrintCanBePriced() {
        val priced = spool.copy(initialWeightG = 1000.0, purchasePrice = 200.0)
        val ledger = buildLedger(priced, listOf(print()), emptyList())
        assertEquals(5.2, ledger.estimatedCost!!, 0.0)
        assertNull(buildLedger(priced.copy(purchasePrice = null), listOf(print()), emptyList()).estimatedCost)
        assertNull(buildLedger(priced.copy(purchasePrice = Double.NaN), listOf(print()), emptyList()).estimatedCost)
    }

    @Test
    fun changingAnEntrySpoolIsProjectedWithoutTouchingOtherSpools() {
        val newSpool = spool.copy(id = "spool-2", name = "Blue PETG", initialWeightG = 500.0, material = FilamentMaterial.PETG)
        val oldPrint = print(id = "edit-me", quantity = 1, grams = 20.0)
        val candidate = oldPrint.copy(spoolId = newSpool.id, gramsPerItem = 30.0)
        val projected =
            projectBalance(
                spool = newSpool,
                existingPrints = listOf(oldPrint),
                existingAdjustments = emptyList(),
                replacedPrintId = "edit-me",
                candidatePrint = candidate,
            )
        assertEquals(470.0, projected, 0.0)
        assertEquals(80.0, calculateBalance(spool, listOf(oldPrint), emptyList()), 0.0)
    }

    @Test
    fun materialFallbackAndCompactFormatting() {
        assertEquals("PLA", effectiveMaterial(spool))
        assertEquals("Unspecified", effectiveMaterial(spool.copy(material = null)))
        assertEquals("Carbon Nylon", effectiveMaterial(spool.copy(material = FilamentMaterial.OTHER, customMaterial = "Carbon Nylon")))
        assertEquals("Other", effectiveMaterial(spool.copy(material = FilamentMaterial.OTHER, customMaterial = "  ")))
        assertEquals("Unspecified", effectiveMaterial(spool.copy(material = null)))
        assertEquals("1,234.50 g", formatGramsCompact(1234.5))
        assertEquals("1,234.60 g", formatGramsCompact(1234.6))
        assertEquals(100.0, progressPercent(100.0, 150.0), 0.0)
        assertEquals(0.0, progressPercent(100.0, -20.0), 0.0)
        assertEquals(LocalDate.of(2026, 1, 1), LocalDate.ofInstant(base, java.time.ZoneOffset.UTC))
    }

    @Test
    fun moneyUsesHkdWhenCurrencyIsMissingOrBlank() {
        val hkd = formatMoney(12.5, "HKD")
        assertEquals(hkd, formatMoney(12.5, null))
        assertEquals(hkd, formatMoney(12.5, "   "))
        assertEquals(hkd, formatMoney(12.5, ""))
    }

    @Test
    fun extremeButSupportedCostsDoNotSaturateDuringRounding() {
        val heavy = spool.copy(initialWeightG = 0.001, purchasePrice = 1_000_000_000.0)
        val hugePrint = print(quantity = 1_000_000, grams = 1_000_000.0)
        val cost = estimatedPrintCost(hugePrint, heavy)!!
        assertTrue(cost.isFinite())
        assertEquals(1e24, cost, 1e12)
        assertEquals(1e24, buildLedger(heavy, listOf(hugePrint), emptyList()).estimatedCost!!, 1e12)
        assertEquals(-1e24, roundTo(-1e24, 4), 1e12)
    }

    @Test
    fun projectionOnlyReplacesARecordOfTheSameType() {
        val sharedPrint = print(id = "shared", quantity = 1, grams = 10.0)
        val sharedAdjustment = adjustment(id = "shared", kind = AdjustmentKind.ADD, amount = 20.0)
        val editedPrint = sharedPrint.copy(gramsPerItem = 15.0)

        val projected =
            projectBalance(
                spool = spool,
                existingPrints = listOf(sharedPrint),
                existingAdjustments = listOf(sharedAdjustment),
                replacedPrintId = sharedPrint.id,
                candidatePrint = editedPrint,
            )

        // 100 - 15 + 20: the adjustment with the same ID stays in the ledger.
        assertEquals(105.0, projected, 0.0)
    }

    @Test
    fun projectionUsesTheCandidatesSelectedDateTime() {
        val setToCount =
            adjustment(
                id = "count",
                kind = AdjustmentKind.SET,
                amount = 50.0,
                adjustedAt = Instant.parse("2026-01-02T10:00:00Z"),
            )
        val early = print(quantity = 1, grams = 10.0, printedAt = Instant.parse("2026-01-01T10:00:00Z"))
        val late = print(quantity = 1, grams = 10.0, printedAt = Instant.parse("2026-01-03T10:00:00Z"))

        assertEquals(50.0, projectBalance(spool, emptyList(), listOf(setToCount), candidatePrint = early), 0.0)
        assertEquals(40.0, projectBalance(spool, emptyList(), listOf(setToCount), candidatePrint = late), 0.0)
    }

    @Test
    fun stockLabelsKeepSignsAndOverfullPercentagesWhileBarsStayClamped() {
        assertEquals(120.0, stockPercent(100.0, 120.0), 0.0)
        assertEquals(-25.0, stockPercent(100.0, -25.0), 0.0)
        assertEquals(100.0, progressPercent(100.0, 120.0), 0.0)
        assertEquals(0.0, progressPercent(100.0, -25.0), 0.0)
        assertEquals("0%", formatStockPercent(0.0))
        assertEquals("<1%", formatStockPercent(0.4))
        assertEquals("−<1%", formatStockPercent(-0.4))
        assertEquals("116%", formatStockPercent(116.213))
        assertEquals("−25%", formatStockPercent(-25.0))
    }
}
