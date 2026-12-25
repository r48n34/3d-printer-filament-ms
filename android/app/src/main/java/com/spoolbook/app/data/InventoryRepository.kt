package com.spoolbook.app.data

import androidx.room.withTransaction
import com.spoolbook.app.data.local.AdjustmentDao
import com.spoolbook.app.data.local.AdjustmentEntity
import com.spoolbook.app.data.local.PrintDao
import com.spoolbook.app.data.local.PrintEntity
import com.spoolbook.app.data.local.SpoolDao
import com.spoolbook.app.data.local.SpoolEntity
import com.spoolbook.app.data.local.SpoolbookDatabase
import com.spoolbook.app.domain.AdjustmentKind
import com.spoolbook.app.domain.AdjustmentRecord
import com.spoolbook.app.domain.FilamentMaterial
import com.spoolbook.app.domain.InventoryConflictException
import com.spoolbook.app.domain.PrintRecord
import com.spoolbook.app.domain.Spool
import com.spoolbook.app.domain.validationError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class InventorySnapshot(
    val spools: List<Spool>,
    val prints: List<PrintRecord>,
    val adjustments: List<AdjustmentRecord>,
)

private fun SpoolEntity.toDomain() =
    Spool(
        id = id,
        name = name,
        initialWeightG = initialWeightG,
        material = FilamentMaterial.fromWire(material),
        customMaterial = customMaterial,
        color = color,
        brand = brand,
        purchaseDate = purchaseDate?.let(LocalDate::parse),
        purchasePrice = purchasePrice,
        purchaseCurrency = purchaseCurrency,
        notes = notes,
        archivedAt = archivedAt?.let(Instant::parse),
        createdAt = Instant.parse(createdAt),
        updatedAt = Instant.parse(updatedAt),
        revision = revision,
    )

private fun Spool.toEntity() =
    SpoolEntity(
        id = id,
        name = name,
        initialWeightG = initialWeightG,
        material = material?.label,
        customMaterial = customMaterial,
        color = color,
        brand = brand,
        purchaseDate = purchaseDate?.toString(),
        purchasePrice = purchasePrice,
        purchaseCurrency = purchaseCurrency,
        notes = notes,
        archivedAt = archivedAt?.toString(),
        createdAt = createdAt.toString(),
        updatedAt = updatedAt.toString(),
        revision = revision,
    )

private fun PrintEntity.toDomain() =
    PrintRecord(
        id = id,
        spoolId = spoolId,
        projectName = projectName,
        quantity = quantity,
        gramsPerItem = gramsPerItem,
        printedAt = Instant.parse(printedAt),
        notes = notes,
        createdAt = Instant.parse(createdAt),
        updatedAt = Instant.parse(updatedAt),
        revision = revision,
    )

private fun PrintRecord.toEntity() =
    PrintEntity(
        id = id,
        spoolId = spoolId,
        projectName = projectName,
        quantity = quantity,
        gramsPerItem = gramsPerItem,
        printedAt = printedAt.toString(),
        notes = notes,
        createdAt = createdAt.toString(),
        updatedAt = updatedAt.toString(),
        revision = revision,
    )

private fun AdjustmentEntity.toDomain() =
    AdjustmentRecord(
        id = id,
        spoolId = spoolId,
        kind = AdjustmentKind.fromWire(kind) ?: AdjustmentKind.REMOVE,
        amountG = amountG,
        reason = reason,
        adjustedAt = Instant.parse(adjustedAt),
        notes = notes,
        createdAt = Instant.parse(createdAt),
        updatedAt = Instant.parse(updatedAt),
        revision = revision,
    )

private fun AdjustmentRecord.toEntity() =
    AdjustmentEntity(
        id = id,
        spoolId = spoolId,
        kind = kind.wire,
        amountG = amountG,
        reason = reason,
        adjustedAt = adjustedAt.toString(),
        notes = notes,
        createdAt = createdAt.toString(),
        updatedAt = updatedAt.toString(),
        revision = revision,
    )

/**
 * The single write path to local inventory. A successful transaction is followed
 * by [onMutation], which the app uses to schedule a widget refresh.
 */
class InventoryRepository(
    private val database: SpoolbookDatabase,
    private val now: () -> Instant = Instant::now,
    private val newId: () -> String = { UUID.randomUUID().toString() },
    private val onMutation: () -> Unit = {},
) {
    private val spoolDao: SpoolDao = database.spoolDao()
    private val printDao: PrintDao = database.printDao()
    private val adjustmentDao: AdjustmentDao = database.adjustmentDao()
    private val writeMutex = Mutex()

    val spools: Flow<List<Spool>> = spoolDao.observeAll().map { rows -> rows.map { it.toDomain() } }
    val prints: Flow<List<PrintRecord>> = printDao.observeAll().map { rows -> rows.map { it.toDomain() } }
    val adjustments: Flow<List<AdjustmentRecord>> = adjustmentDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    // A cascade or restore changes several tables in one commit. Read them together.
    val inventory: Flow<InventorySnapshot> =
        database.invalidationTracker
            .createFlow("spools", "prints", "adjustments")
            .conflate()
            .map { snapshot() }

    fun newId(): String = newId.invoke()

    fun now(): Instant = now.invoke()

    suspend fun findSpool(id: String): Spool? = spoolDao.findById(id)?.toDomain()

    suspend fun findPrint(id: String): PrintRecord? = printDao.findById(id)?.toDomain()

    suspend fun findAdjustment(id: String): AdjustmentRecord? = adjustmentDao.findById(id)?.toDomain()

    private fun conflict(): Nothing =
        throw InventoryConflictException(
            "This record changed or was removed after you opened it. Reopen it to see the latest version.",
        )

    suspend fun saveSpool(
        spool: Spool,
        expectNew: Boolean? = null,
    ) {
        spool.validationError()?.let { throw IllegalArgumentException(it) }
        var mutated = false
        writeMutex.withLock {
            database.withTransaction {
                val current = spoolDao.findById(spool.id)?.toDomain()
                val instant = now()
                if (current == null) {
                    if (expectNew == false) conflict()
                    if (spool.revision != 1L) conflict()
                    spoolDao.upsert(spool.copy(updatedAt = instant, revision = 1).toEntity())
                    mutated = true
                } else {
                    if (current.createdAt != spool.createdAt) conflict()
                    if (spool.copy(updatedAt = current.updatedAt, revision = current.revision) == current) return@withTransaction
                    if (expectNew == true || spool.revision != current.revision) conflict()
                    spoolDao.upsert(
                        spool.copy(createdAt = current.createdAt, updatedAt = instant, revision = current.revision + 1).toEntity(),
                    )
                    mutated = true
                }
            }
        }
        if (mutated) onMutation()
    }

    suspend fun setArchived(
        spoolId: String,
        archived: Boolean,
        expectedRevision: Long,
    ) {
        var mutated = false
        writeMutex.withLock {
            database.withTransaction {
                val current = requireNotNull(spoolDao.findById(spoolId)) { "This spool is no longer available." }.toDomain()
                if (current.revision != expectedRevision) conflict()
                if ((current.archivedAt != null) == archived) return@withTransaction
                val instant = now()
                spoolDao.upsert(
                    current
                        .copy(
                            archivedAt = if (archived) instant else null,
                            updatedAt = instant,
                            revision = current.revision + 1,
                        ).toEntity(),
                )
                mutated = true
            }
        }
        if (mutated) onMutation()
    }

    /** Deletes a spool and, through the foreign-key cascades, its prints and adjustments. */
    suspend fun deleteSpool(
        spoolId: String,
        expectedRevision: Long,
    ) {
        var deleted = false
        writeMutex.withLock {
            database.withTransaction {
                val current = spoolDao.findById(spoolId) ?: return@withTransaction
                if (current.revision != expectedRevision) conflict()
                spoolDao.deleteById(spoolId)
                deleted = true
            }
        }
        if (deleted) onMutation()
    }

    suspend fun savePrint(
        print: PrintRecord,
        expectNew: Boolean? = null,
    ) {
        print.validationError()?.let { throw IllegalArgumentException(it) }
        var mutated = false
        writeMutex.withLock {
            database.withTransaction {
                val target =
                    requireNotNull(spoolDao.findById(print.spoolId)?.toDomain()) {
                        "Choose an available filament spool."
                    }
                val current = printDao.findById(print.id)?.toDomain()
                val instant = now()
                if (current == null) {
                    if (expectNew == false) conflict()
                    if (print.revision != 1L) conflict()
                    if (target.archivedAt != null) error("Restore this archived spool before logging to it.")
                    printDao.upsert(print.copy(createdAt = print.createdAt, updatedAt = instant, revision = 1).toEntity())
                    mutated = true
                } else {
                    if (current.createdAt != print.createdAt) conflict()
                    if (print.copy(updatedAt = current.updatedAt, revision = current.revision) == current) return@withTransaction
                    if (expectNew == true || print.revision != current.revision) conflict()
                    if (target.archivedAt != null && target.id != current.spoolId) {
                        error("Restore this archived spool before logging to it.")
                    }
                    printDao.upsert(
                        print.copy(createdAt = current.createdAt, updatedAt = instant, revision = current.revision + 1).toEntity(),
                    )
                    mutated = true
                }
            }
        }
        if (mutated) onMutation()
    }

    suspend fun deletePrint(
        id: String,
        expectedRevision: Long,
        expectedCreatedAt: Instant,
    ) {
        deleteHistoryRecord(
            id = id,
            load = { printDao.findById(id)?.toDomain() },
            delete = { printDao.deleteById(id) },
            expectedRevision = expectedRevision,
            expectedCreatedAt = expectedCreatedAt,
        )
    }

    suspend fun saveAdjustment(
        adjustment: AdjustmentRecord,
        expectNew: Boolean? = null,
    ) {
        adjustment.validationError()?.let { throw IllegalArgumentException(it) }
        var mutated = false
        writeMutex.withLock {
            database.withTransaction {
                val target =
                    requireNotNull(spoolDao.findById(adjustment.spoolId)?.toDomain()) {
                        "Choose an available filament spool."
                    }
                val current = adjustmentDao.findById(adjustment.id)?.toDomain()
                val instant = now()
                if (current == null) {
                    if (expectNew == false) conflict()
                    if (adjustment.revision != 1L) conflict()
                    if (target.archivedAt != null) error("Restore this archived spool before adjusting it.")
                    adjustmentDao.upsert(adjustment.copy(updatedAt = instant, revision = 1).toEntity())
                    mutated = true
                } else {
                    if (current.createdAt != adjustment.createdAt) conflict()
                    if (adjustment.copy(updatedAt = current.updatedAt, revision = current.revision) == current) {
                        return@withTransaction
                    }
                    if (expectNew == true || adjustment.revision != current.revision) conflict()
                    if (target.archivedAt != null && target.id != current.spoolId) {
                        error("Restore this archived spool before adjusting it.")
                    }
                    adjustmentDao.upsert(
                        adjustment.copy(updatedAt = instant, revision = current.revision + 1).toEntity(),
                    )
                    mutated = true
                }
            }
        }
        if (mutated) onMutation()
    }

    suspend fun deleteAdjustment(
        id: String,
        expectedRevision: Long,
        expectedCreatedAt: Instant,
    ) {
        deleteHistoryRecord(
            id = id,
            load = { adjustmentDao.findById(id)?.toDomain() },
            delete = { adjustmentDao.deleteById(id) },
            expectedRevision = expectedRevision,
            expectedCreatedAt = expectedCreatedAt,
        )
    }

    private suspend fun deleteHistoryRecord(
        id: String,
        load: suspend () -> Any?,
        delete: suspend () -> Unit,
        expectedRevision: Long,
        expectedCreatedAt: Instant,
    ) {
        var deleted = false
        writeMutex.withLock {
            database.withTransaction {
                val existing = load() ?: return@withTransaction
                val revision =
                    when (existing) {
                        is PrintRecord -> existing.revision
                        is AdjustmentRecord -> existing.revision
                        else -> conflict()
                    }
                val createdAt =
                    when (existing) {
                        is PrintRecord -> existing.createdAt
                        is AdjustmentRecord -> existing.createdAt
                        else -> conflict()
                    }
                if (revision != expectedRevision) conflict()
                if (createdAt != expectedCreatedAt) conflict()
                // Keep the ID in the signature so callers cannot accidentally delete a different operation.
                require(id.isNotBlank())
                delete()
                deleted = true
            }
        }
        if (deleted) onMutation()
    }

    /** Reads all three tables in one transaction for a consistent export snapshot. */
    suspend fun snapshot(): InventorySnapshot =
        database.withTransaction {
            InventorySnapshot(
                spools = spoolDao.getAll().map { it.toDomain() },
                prints = printDao.getAll().map { it.toDomain() },
                adjustments = adjustmentDao.getAll().map { it.toDomain() },
            )
        }

    /** Atomically replaces everything. Any exception rolls the transaction back. */
    suspend fun replaceAll(snapshot: InventorySnapshot) {
        snapshot.validationError()?.let { throw IllegalArgumentException(it) }
        writeMutex.withLock {
            database.withTransaction {
                // Backup v1 omits revisions. Invalidate open editors and confirmations for reused IDs.
                val spoolRevisions = spoolDao.revisions()
                val printRevisions = printDao.revisions()
                val adjustmentRevisions = adjustmentDao.revisions()
                adjustmentDao.deleteAll()
                printDao.deleteAll()
                spoolDao.deleteAll()
                spoolDao.insertAll(snapshot.spools.map { it.copy(revision = (spoolRevisions[it.id] ?: 0L) + 1).toEntity() })
                printDao.insertAll(snapshot.prints.map { it.copy(revision = (printRevisions[it.id] ?: 0L) + 1).toEntity() })
                adjustmentDao.insertAll(snapshot.adjustments.map { it.copy(revision = (adjustmentRevisions[it.id] ?: 0L) + 1).toEntity() })
            }
        }
        onMutation()
    }
}
