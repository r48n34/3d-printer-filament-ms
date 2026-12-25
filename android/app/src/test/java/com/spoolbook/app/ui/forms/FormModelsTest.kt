package com.spoolbook.app.ui.forms

import com.spoolbook.app.domain.AdjustmentKind
import com.spoolbook.app.domain.AdjustmentRecord
import com.spoolbook.app.domain.FilamentMaterial
import com.spoolbook.app.domain.PrintRecord
import com.spoolbook.app.domain.Spool
import com.spoolbook.app.domain.validationError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class FormModelsTest {
    private val created = Instant.parse("2026-01-01T00:00:00Z")

    @Test
    fun noteEditsPreserveExactTimesDuringRepeatedHour() {
        val zone = ZoneId.of("America/New_York")
        val time = Instant.parse("2026-11-01T06:30:42.123Z")
        val print =
            PrintRecord(
                id = "p",
                spoolId = "s",
                projectName = "Part",
                quantity = 1,
                gramsPerItem = 10.0,
                printedAt = time,
                createdAt = time,
                updatedAt = time,
            )
        val adjustment =
            AdjustmentRecord(
                id = "a",
                spoolId = "s",
                kind = AdjustmentKind.SET,
                amountG = 10.0,
                reason = "Count",
                adjustedAt = time,
                createdAt = time,
                updatedAt = time,
            )
        val draft = print.toDraft(zone).copy(notes = "Edited")
        assertEquals(time, draft.toPrint(print, time, "unused", zone).printedAt)
        assertEquals(
            time,
            adjustment
                .toDraft(zone)
                .copy(notes = "Edited")
                .toAdjustment(adjustment, time, "unused", zone)
                .adjustedAt,
        )
        assertEquals(Instant.parse("2026-11-01T07:30:00Z"), draft.copy(hour = 2).toPrint(print, time, "unused", zone).printedAt)
    }

    @Test
    fun numericDraftsRoundTripWithoutScientificNotation() {
        for (value in listOf(0.00001, 0.001, 12.50, 10000000.25, 1000000000.0)) {
            assertEquals(value, parseDecimalInput(formatNumberForInput(value)))
        }
    }

    @Test
    fun numericBoundsRejectValuesThatCanOverflowLedgerMath() {
        assertTrue(SpoolDraft(name = "PLA", initialWeightG = "1e300").validate().hasErrors)
        assertTrue(SpoolDraft(name = "PLA", initialWeightG = "1000000000").validate().hasErrors)
        assertTrue(SpoolDraft(name = "PLA", purchasePrice = "10000000000").validate().hasErrors)
        assertTrue(PrintDraft(spoolId = "s1", projectName = "Part", quantity = "1000001", gramsPerItem = "10").validate().hasErrors)
        assertTrue(PrintDraft(spoolId = "s1", projectName = "Part", quantity = "1", gramsPerItem = "1000001").validate().hasErrors)
        assertTrue(AdjustmentDraft(spoolId = "s1", kind = AdjustmentKind.ADD, amountG = "0", reason = "x").validate().hasErrors)
        assertFalse(AdjustmentDraft(spoolId = "s1", kind = AdjustmentKind.SET, amountG = "0", reason = "x").validate().hasErrors)
    }

    @Test
    fun retryingANewPrintReusesItsSavedIdentityAndCreationTime() {
        val firstNow = Instant.parse("2026-02-01T10:00:00Z")
        val retryNow = firstNow.plusSeconds(2)
        val draft =
            PrintDraft(
                spoolId = "s1",
                projectName = "Bracket",
                quantity = "2",
                gramsPerItem = "12.5",
                date = LocalDate.of(2026, 2, 1),
                hour = 9,
                minute = 30,
                recordId = "saved-operation-id",
                createdAt = firstNow,
            )
        val first = draft.toPrint(null, firstNow, newId = "unused")
        val retry = draft.toPrint(null, retryNow, newId = "another-unused-id")
        assertEquals("saved-operation-id", first.id)
        assertEquals(first.id, retry.id)
        assertEquals(first.createdAt, retry.createdAt)
        assertEquals(first.printedAt, retry.printedAt)
        assertEquals(first.copy(updatedAt = retry.updatedAt), retry)
        assertNull(first.validationError())
    }

    @Test
    fun editsKeepTheRevisionTheyWereOpenedAt() {
        val original =
            PrintRecord(
                id = "p1",
                spoolId = "s1",
                projectName = "Opened project",
                quantity = 1,
                gramsPerItem = 10.0,
                printedAt = created,
                createdAt = created,
                updatedAt = created,
                revision = 4,
            )
        val draft = original.toDraft(ZoneOffset.UTC).copy(projectName = "My edit")
        assertEquals(4L, draft.baseRevision)
        val saved = draft.toPrint(original.copy(revision = 7, projectName = "Newer project"), created, "unused", ZoneOffset.UTC)
        assertEquals(4L, saved.revision)
        assertEquals("My edit", saved.projectName)

        val spool =
            Spool(
                id = "s1",
                name = "Opened spool",
                initialWeightG = 1_000.0,
                material = FilamentMaterial.PLA,
                createdAt = created,
                updatedAt = created,
                revision = 3,
            )
        val spoolDraft = spool.toDraft().copy(name = "My spool")
        assertEquals(3L, spoolDraft.baseRevision)
        assertEquals(3L, spoolDraft.toSpool(spool.copy(revision = 8), created, "unused").revision)

        val adjustment =
            AdjustmentRecord(
                id = "a1",
                spoolId = "s1",
                kind = AdjustmentKind.ADD,
                amountG = 20.0,
                reason = "Opened reason",
                adjustedAt = created,
                createdAt = created,
                updatedAt = created,
                revision = 6,
            )
        val adjustmentDraft = adjustment.toDraft(ZoneOffset.UTC).copy(reason = "My reason")
        assertEquals(6L, adjustmentDraft.baseRevision)
        assertEquals(6L, adjustmentDraft.toAdjustment(adjustment.copy(revision = 9), created, "unused", ZoneOffset.UTC).revision)
    }
}
