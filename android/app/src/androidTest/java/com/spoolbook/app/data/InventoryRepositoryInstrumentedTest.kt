package com.spoolbook.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.spoolbook.app.data.local.SpoolbookDatabase
import com.spoolbook.app.domain.AdjustmentKind
import com.spoolbook.app.domain.AdjustmentRecord
import com.spoolbook.app.domain.FilamentMaterial
import com.spoolbook.app.domain.InventoryConflictException
import com.spoolbook.app.domain.PrintRecord
import com.spoolbook.app.domain.Spool
import com.spoolbook.app.ui.forms.toAdjustment
import com.spoolbook.app.ui.forms.toDraft
import com.spoolbook.app.ui.forms.toPrint
import com.spoolbook.app.ui.forms.toSpool
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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
        database =
            Room
                .inMemoryDatabaseBuilder(context, SpoolbookDatabase::class.java)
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
    fun inventoryEmitsWholeSnapshotsDuringReplacement() =
        runBlocking {
            val before = InventorySnapshot(listOf(spool("old", "PLA")), listOf(print("p", "old")), emptyList())
            val after = InventorySnapshot(listOf(spool("new", "PETG")), emptyList(), listOf(adjustment("a", "new", AdjustmentKind.ADD)))
            repository.replaceAll(before)
            val emissions =
                withTimeout(10_000) {
                    repository.inventory
                        .onEach { if (it == before) repository.replaceAll(after) }
                        .take(2)
                        .toList()
                }
            assertEquals(listOf(before, after), emissions)
        }

    @Test
    fun restoringMatchingIdsInvalidatesOldConfirmations() =
        runBlocking {
            val original =
                InventorySnapshot(
                    listOf(spool("s", "PLA")),
                    listOf(print("p", "s")),
                    listOf(adjustment("a", "s", AdjustmentKind.SET)),
                )
            repository.replaceAll(original)
            repository.replaceAll(original)
            val restored = repository.snapshot()
            assertEquals(2L, restored.spools.single().revision)
            assertEquals(2L, restored.prints.single().revision)
            assertEquals(2L, restored.adjustments.single().revision)
            try {
                repository.deleteSpool("s", 1L)
                fail("A confirmation from before restore must not cascade-delete the restored inventory")
            } catch (_: InventoryConflictException) {
                assertEquals(restored, repository.snapshot())
            }
        }

    @Test
    fun changedCreateRetryCannotOverwriteCommittedPrint() =
        runBlocking {
            repository.saveSpool(spool("s", "PLA"))
            val record = print("p", "s")
            repository.savePrint(record, expectNew = true)
            repository.savePrint(record, expectNew = true)
            try {
                repository.savePrint(record.copy(quantity = record.quantity + 1), expectNew = true)
                fail("A changed retry must be an explicit edit")
            } catch (_: InventoryConflictException) {
                assertEquals(record.quantity, repository.findPrint("p")!!.quantity)
                assertEquals(2, mutations)
            }
        }

    @Test
    fun deletingSpoolCascadesToPrintsAndAdjustments() =
        runBlocking {
            val spool = spool("s1", "Galaxy PLA")
            repository.saveSpool(spool)
            repository.savePrint(print("p1", "s1"))
            repository.saveAdjustment(adjustment("a1", "s1", AdjustmentKind.ADD))
            assertEquals(3, mutations)

            repository.deleteSpool("s1", expectedRevision = 1)

            val snapshot = repository.snapshot()
            assertTrue(snapshot.spools.isEmpty())
            assertTrue(snapshot.prints.isEmpty())
            assertTrue(snapshot.adjustments.isEmpty())
            assertEquals(4, mutations)
        }

    @Test
    fun replaceAllRoundTripsEveryFieldAndReplacesOldData() =
        runBlocking {
            repository.saveSpool(spool("old", "Old spool"))
            repository.savePrint(print("old-print", "old"))

            val snapshot =
                InventorySnapshot(
                    spools =
                        listOf(
                            spool("s1", "Galaxy PLA", archivedAt = Instant.parse("2026-02-01T00:00:00Z")),
                            spool("s2", "Carbon nylon", material = FilamentMaterial.OTHER, customMaterial = "Carbon Nylon"),
                        ),
                    prints =
                        listOf(
                            print("p1", "s1").copy(notes = "Solid infill", quantity = 3, gramsPerItem = 12.5),
                        ),
                    adjustments =
                        listOf(
                            adjustment("a1", "s1", AdjustmentKind.SET).copy(notes = "Shelf count", amountG = 420.0),
                        ),
                )

            repository.replaceAll(snapshot)

            assertEquals(snapshot, repository.snapshot())
            assertEquals(3, mutations)
        }

    @Test
    fun replaceAllRollsBackAndLeavesExistingInventoryUntouchedOnFailure() =
        runBlocking {
            val original =
                InventorySnapshot(
                    spools = listOf(spool("s1", "Galaxy PLA")),
                    prints = listOf(print("p1", "s1")),
                    adjustments = listOf(adjustment("a1", "s1", AdjustmentKind.REMOVE)),
                )
            repository.replaceAll(original)
            val mutationsBeforeFailure = mutations

            val invalid =
                InventorySnapshot(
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

    @Test
    fun retryingSameCreateIsIdempotentButAStaleEditConflicts() =
        runBlocking {
            repository.saveSpool(spool("s1", "PLA"))
            val original = print("p1", "s1")
            repository.savePrint(original)
            val afterCreate = repository.snapshot()
            assertEquals(2, mutations)
            assertEquals(1L, afterCreate.prints.single().revision)

            // A retry after an ambiguous commit must not insert another deduction or mutate anything.
            repository.savePrint(original)
            assertEquals(afterCreate, repository.snapshot())
            assertEquals(2, mutations)

            repository.savePrint(original.copy(gramsPerItem = 100.0))
            assertEquals(3, mutations)
            assertEquals(
                2L,
                repository
                    .snapshot()
                    .prints
                    .single()
                    .revision,
            )

            try {
                repository.savePrint(original.copy(gramsPerItem = 120.0))
                fail("A stale revision must not overwrite a newer print")
            } catch (_: Exception) {
                // Expected conflict; the newer stored print remains intact.
            }
            assertEquals(
                100.0,
                repository
                    .snapshot()
                    .prints
                    .single()
                    .gramsPerItem,
                0.0,
            )
        }

    @Test
    fun concurrentWritersUseCompareAndSetInsteadOfLastWriterWins() =
        runBlocking {
            repository.saveSpool(spool("s1", "PLA"))
            val original = print("p1", "s1")
            repository.savePrint(original)
            val results =
                listOf(100.0, 120.0)
                    .map { grams ->
                        async {
                            runCatching {
                                repository.savePrint(
                                    original.copy(gramsPerItem = grams, updatedAt = original.updatedAt.plusSeconds(1)),
                                )
                            }
                        }
                    }.awaitAll()
            assertEquals(1, results.count { it.isSuccess })
            assertEquals(1, results.count { it.isFailure })
            val stored = repository.snapshot().prints.single()
            assertTrue(stored.gramsPerItem == 100.0 || stored.gramsPerItem == 120.0)
            assertEquals(2L, stored.revision)
        }

    @Test
    fun archivedTargetIsRecheckedInsideWriteAndNewEntryIsRejected() =
        runBlocking {
            repository.saveSpool(spool("s1", "PLA", archivedAt = Instant.parse("2026-02-01T00:00:00Z")))
            try {
                repository.savePrint(print("p1", "s1"))
                fail("An archived spool must not receive a new print")
            } catch (_: IllegalStateException) {
                // Expected domain-level rejection before insert.
            }
            assertTrue(repository.snapshot().prints.isEmpty())
        }

    @Test
    fun staleEditCannotResurrectADeletedSpool() =
        runBlocking {
            val original = spool("s1", "PLA")
            repository.saveSpool(original)
            repository.deleteSpool("s1", expectedRevision = 1)
            try {
                repository.saveSpool(original.copy(name = "Edited"), expectNew = false)
                fail("An edit opened before deletion must not recreate its spool")
            } catch (_: Exception) {
                // Expected conflict: only a new save may recreate this ID.
            }
            assertTrue(repository.snapshot().spools.isEmpty())
        }

    @Test
    fun draftCommandsRejectEditsBuiltFromAnOldRevision() =
        runBlocking {
            val now = Instant.parse("2026-03-01T12:00:00Z")
            repository.saveSpool(spool("s1", "Opened spool"))
            val openedSpool = repository.findSpool("s1")!!
            val spoolDraft = openedSpool.toDraft().copy(name = "My stale spool")
            repository.saveSpool(openedSpool.copy(name = "Newer spool"))
            try {
                repository.saveSpool(spoolDraft.toSpool(repository.findSpool("s1")!!, now, "unused"), expectNew = false)
                fail("A stale spool form must not overwrite a newer spool")
            } catch (_: InventoryConflictException) {
                // Expected compare-and-set conflict.
            }
            assertEquals("Newer spool", repository.findSpool("s1")!!.name)

            repository.savePrint(print("p1", "s1"))
            val openedPrint = repository.findPrint("p1")!!
            val printDraft = openedPrint.toDraft().copy(projectName = "My stale print")
            repository.savePrint(openedPrint.copy(projectName = "Newer print"), expectNew = false)
            try {
                repository.savePrint(printDraft.toPrint(repository.findPrint("p1")!!, now, "unused"), expectNew = false)
                fail("A stale print form must not overwrite a newer print")
            } catch (_: InventoryConflictException) {
                // Expected compare-and-set conflict.
            }
            assertEquals("Newer print", repository.findPrint("p1")!!.projectName)

            repository.saveAdjustment(adjustment("a1", "s1", AdjustmentKind.ADD))
            val openedAdjustment = repository.findAdjustment("a1")!!
            val adjustmentDraft = openedAdjustment.toDraft().copy(reason = "My stale adjustment")
            repository.saveAdjustment(openedAdjustment.copy(reason = "Newer adjustment"), expectNew = false)
            try {
                repository.saveAdjustment(
                    adjustmentDraft.toAdjustment(repository.findAdjustment("a1")!!, now, "unused"),
                    expectNew = false,
                )
                fail("A stale adjustment form must not overwrite a newer adjustment")
            } catch (_: InventoryConflictException) {
                // Expected compare-and-set conflict.
            }
            assertEquals("Newer adjustment", repository.findAdjustment("a1")!!.reason)
        }

    @Test
    fun staleArchiveAndDeleteConfirmationsCannotChangeNewerRecords() =
        runBlocking {
            repository.saveSpool(spool("s1", "Guarded spool"))
            repository.savePrint(print("p1", "s1"))

            repository.setArchived("s1", archived = true, expectedRevision = 1)
            try {
                repository.setArchived("s1", archived = false, expectedRevision = 1)
                fail("An old restore confirmation must not change a newer spool revision")
            } catch (_: InventoryConflictException) {
                // Expected compare-and-set conflict.
            }
            try {
                repository.deleteSpool("s1", expectedRevision = 1)
                fail("An old delete confirmation must not remove a newer spool revision")
            } catch (_: InventoryConflictException) {
                // Expected compare-and-set conflict.
            }
            assertEquals(2L, repository.findSpool("s1")!!.revision)

            repository.deleteSpool("s1", expectedRevision = 2)
            repository.deleteSpool("s1", expectedRevision = 2)
            assertTrue(repository.findSpool("s1") == null)

            repository.saveSpool(spool("s2", "Print guard"))
            repository.savePrint(print("p2", "s2"))
            val opened = repository.findPrint("p2")!!
            repository.savePrint(opened.copy(notes = "Newer print"), expectNew = false)
            try {
                repository.deletePrint("p2", expectedRevision = 1, expectedCreatedAt = opened.createdAt)
                fail("An old delete confirmation must not remove a newer print revision")
            } catch (_: InventoryConflictException) {
                // Expected compare-and-set conflict.
            }
            assertEquals("Newer print", repository.findPrint("p2")!!.notes)
            repository.deletePrint("p2", expectedRevision = 2, expectedCreatedAt = opened.createdAt)
            repository.deletePrint("p2", expectedRevision = 2, expectedCreatedAt = opened.createdAt)
            assertTrue(repository.findPrint("p2") == null)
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

    private fun print(
        id: String,
        spoolId: String,
    ) = PrintRecord(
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

    private fun adjustment(
        id: String,
        spoolId: String,
        kind: AdjustmentKind,
    ) = AdjustmentRecord(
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
