package com.spoolbook.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.spoolbook.app.data.local.SpoolbookDatabase
import com.spoolbook.app.domain.AdjustmentKind
import com.spoolbook.app.domain.AdjustmentRecord
import com.spoolbook.app.domain.FilamentMaterial
import com.spoolbook.app.domain.PrintRecord
import com.spoolbook.app.domain.Spool
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class InventoryRepositoryInstrumentedTest {
    private lateinit var database: SpoolbookDatabase
    private var mutations = 0
    private lateinit var repository: InventoryRepository

    @Before
    fun createDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, SpoolbookDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        mutations = 0
        repository = InventoryRepository(database, onMutation = { mutations++ })
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun deletingSpoolCascadesToPrintsAndAdjustments() = runBlocking {
        val spool = spool("s1", "Galaxy PLA")
        repository.saveSpool(spool)
        repository.savePrint(print("p1", "s1"))
        repository.saveAdjustment(adjustment("a1", "s1", AdjustmentKind.ADD))
        assertEquals(3, mutations)

        repository.deleteSpool("s1")

        val snapshot = repository.snapshot()
        assertTrue(snapshot.spools.isEmpty())
        assertTrue(snapshot.prints.isEmpty())
        assertTrue(snapshot.adjustments.isEmpty())
        assertEquals(4, mutations)
    }

    @Test
    fun replaceAllRoundTripsEveryFieldAndReplacesOldData() = runBlocking {
        repository.saveSpool(spool("old", "Old spool"))
        repository.savePrint(print("old-print", "old"))

        val snapshot = InventorySnapshot(
            spools = listOf(
                spool("s1", "Galaxy PLA", archivedAt = Instant.parse("2026-02-01T00:00:00Z")),
                spool("s2", "Carbon nylon", material = FilamentMaterial.OTHER, customMaterial = "Carbon Nylon"),
            ),
            prints = listOf(
                print("p1", "s1").copy(notes = "Solid infill", quantity = 3, gramsPerItem = 12.5),
            ),
            adjustments = listOf(
                adjustment("a1", "s1", AdjustmentKind.SET).copy(notes = "Shelf count", amountG = 420.0),
            ),
        )

        repository.replaceAll(snapshot)

        assertEquals(snapshot, repository.snapshot())
        assertEquals(3, mutations)
    }

    @Test
    fun replaceAllRollsBackAndLeavesExistingInventoryUntouchedOnFailure() = runBlocking {
        val original = InventorySnapshot(
            spools = listOf(spool("s1", "Galaxy PLA")),
            prints = listOf(print("p1", "s1")),
            adjustments = listOf(adjustment("a1", "s1", AdjustmentKind.REMOVE)),
        )
        repository.replaceAll(original)
        val mutationsBeforeFailure = mutations

        val invalid = InventorySnapshot(
            spools = listOf(spool("replacement", "Replacement")),
            prints = listOf(print("orphan", "missing-spool")),
            adjustments = emptyList(),
        )
        try {
            repository.replaceAll(invalid)
            fail("An orphaned print must violate the spool foreign key")
        } catch (_: Exception) {
            // Expected: Room rolls the entire replacement transaction back.
        }

        assertEquals(original, repository.snapshot())
        assertEquals(mutationsBeforeFailure, mutations)
    }

    private fun spool(
        id: String,
        name: String,
        material: FilamentMaterial = FilamentMaterial.PLA,
        customMaterial: String? = null,
        archivedAt: Instant? = null,
    ) = Spool(
        id = id,
        name = name,
        initialWeightG = 1_000.0,
        material = material,
        customMaterial = customMaterial,
        color = "#2F7D5B",
        brand = "Orbit Works",
        purchaseDate = LocalDate.parse("2026-01-15"),
        purchasePrice = 28.5,
        purchaseCurrency = "HKD",
        notes = "Ocean blue silk finish",
        archivedAt = archivedAt,
        createdAt = Instant.parse("2026-01-15T08:00:00Z"),
        updatedAt = Instant.parse("2026-01-15T08:00:00Z"),
    )

    private fun print(id: String, spoolId: String) = PrintRecord(
        id = id,
        spoolId = spoolId,
        projectName = "Benchy boat",
        quantity = 1,
        gramsPerItem = 125.0,
        printedAt = Instant.parse("2026-01-16T10:30:00Z"),
        notes = "0.2 mm layers",
        createdAt = Instant.parse("2026-01-16T10:31:00Z"),
        updatedAt = Instant.parse("2026-01-16T10:31:00Z"),
    )

    private fun adjustment(id: String, spoolId: String, kind: AdjustmentKind) = AdjustmentRecord(
        id = id,
        spoolId = spoolId,
        kind = kind,
        amountG = 55.0,
        reason = "Dry-box top-up",
        adjustedAt = Instant.parse("2026-01-17T09:00:00Z"),
        notes = "Returned from second dryer",
        createdAt = Instant.parse("2026-01-17T09:01:00Z"),
        updatedAt = Instant.parse("2026-01-17T09:01:00Z"),
    )
}
