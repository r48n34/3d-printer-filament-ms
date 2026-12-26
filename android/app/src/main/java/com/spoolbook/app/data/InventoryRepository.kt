package com.spoolbook.app.data

import androidx.room.withTransaction
import com.spoolbook.app.data.local.AdjustmentDao
import com.spoolbook.app.data.local.AdjustmentEntity
import com.spoolbook.app.data.local.AmsGroupDao
import com.spoolbook.app.data.local.AmsGroupEntity
import com.spoolbook.app.data.local.PrintDao
import com.spoolbook.app.data.local.PrintEntity
import com.spoolbook.app.data.local.SpoolDao
import com.spoolbook.app.data.local.SpoolEntity
import com.spoolbook.app.data.local.SpoolbookDatabase
import com.spoolbook.app.domain.AdjustmentKind
import com.spoolbook.app.domain.AdjustmentRecord
import com.spoolbook.app.domain.AmsGroup
import com.spoolbook.app.domain.FilamentMaterial
import com.spoolbook.app.domain.InventoryConflictException
import com.spoolbook.app.domain.PrintRecord
import com.spoolbook.app.domain.Spool
import com.spoolbook.app.domain.normalizeLabels
import com.spoolbook.app.domain.validationError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

private fun decodeLabels(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching { normalizeLabels(Json.decodeFromString<List<String>>(raw)) }
        .getOrElse { normalizeLabels(raw.split(";", "|", ",")) }
}

private fun encodeLabels(labels: List<String>): String? =
    normalizeLabels(labels).takeIf { it.isNotEmpty() }?.let { Json.encodeToString(it) }

data class InventorySnapshot(
    val spools: List<Spool>,
    val prints: List<PrintRecord>,
    val adjustments: List<AdjustmentRecord>,
    val amsGroups: List<AmsGroup> = emptyList(),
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
        labels = decodeLabels(labels),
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
        labels = encodeLabels(labels),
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
        amsPrintId = amsPrintId,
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
        amsPrintId = amsPrintId,
    )

private fun AmsGroupEntity.toDomain() =
    AmsGroup(
        id = id,
        name = name,
        spoolIds = runCatching { Json.decodeFromString<List<String>>(spoolIds) }.getOrDefault(emptyList()),
        notes = notes,
        createdAt = Instant.parse(createdAt),
        updatedAt = Instant.parse(updatedAt),
        revision = revision,
    )

private fun AmsGroup.toEntity() =
    AmsGroupEntity(
        id = id,
        name = name,
        spoolIds = Json.encodeToString(spoolIds),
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
    private val amsGroupDao: AmsGroupDao = database.amsGroupDao()
    private val writeMutex = Mutex()

    val spools: Flow<List<Spool>> = spoolDao.observeAll().map { rows -> rows.map { it.toDomain() } }
    val prints: Flow<List<PrintRecord>> = printDao.observeAll().map { rows -> rows.map { it.toDomain() } }
    val adjustments: Flow<List<AdjustmentRecord>> = adjustmentDao.observeAll().map { rows -> rows.map { it.toDomain() } }
    val amsGroups: Flow<List<AmsGroup>> = amsGroupDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    // A cascade or restore changes several tables in one commit. Read them together.
    val inventory: Flow<InventorySnapshot> =
        database.invalidationTracker
            .createFlow("spools", "prints", "adjustments", "ams_groups")
            .conflate()
            .map { snapshot() }

    fun newId(): String = newId.invoke()

    fun now(): Instant = now.invoke()

    suspend fun findSpool(id: String): Spool? = spoolDao.findById(id)?.toDomain()

    suspend fun findPrint(id: String): PrintRecord? = printDao.findById(id)?.toDomain()

    suspend fun findAdjustment(id: String): AdjustmentRecord? = adjustmentDao.findById(id)?.toDomain()

    suspend fun findAmsGroup(id: String): AmsGroup? = amsGroupDao.findById(id)?.toDomain()

    suspend fun findAmsPrints(amsPrintId: String): List<PrintRecord> = printDao.findByAmsPrintId(amsPrintId).map { it.toDomain() }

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

    suspend fun saveAmsGroup(group: AmsGroup) {
        group.validationError()?.let { throw IllegalArgumentException(it) }
        writeMutex.withLock {
            database.withTransaction {
                val current = amsGroupDao.findById(group.id)?.toDomain()
                val instant = now()
                if (current == null) {
                    amsGroupDao.upsert(group.copy(updatedAt = instant, revision = 1).toEntity())
                } else {
                    amsGroupDao.upsert(
                        group.copy(createdAt = current.createdAt, updatedAt = instant, revision = current.revision + 1).toEntity(),
                    )
                }
            }
        }
        onMutation()
    }

    suspend fun deleteAmsGroup(groupId: String) {
        var deleted = false
        writeMutex.withLock {
            database.withTransaction {
                if (amsGroupDao.findById(groupId) != null) {
                    amsGroupDao.deleteById(groupId)
                    deleted = true
                }
            }
        }
        if (deleted) onMutation()
    }

    /**
     * Atomically creates or updates all spool slices belonging to one multi-color AMS print.
     * Supports adding new spools, removing existing spools, and swapping spools flexibly.
     */
    suspend fun saveAmsPrint(
        amsPrintId: String,
        records: List<PrintRecord>,
    ) {
        require(amsPrintId.isNotBlank()) { "An AMS print needs an ID." }
        require(records.isNotEmpty()) { "Select at least one spool for this AMS print." }
        require(records.map { it.spoolId }.distinct().size == records.size) {
            "Each spool can only appear once in the same AMS print."
        }
        records.forEach { record ->
            record.validationError()?.let { throw IllegalArgumentException(it) }
        }
        writeMutex.withLock {
            database.withTransaction {
                val existingRows = printDao.findByAmsPrintId(amsPrintId).map { it.toDomain() }
                val existingById = existingRows.associateBy { it.id }
                val existingSpoolIds = existingRows.map { it.spoolId }.toSet()
                val instant = now()

                records.forEach { record ->
                    val target =
                        requireNotNull(spoolDao.findById(record.spoolId)?.toDomain()) {
                            "Choose an available filament spool."
                        }
                    if (target.archivedAt != null && record.spoolId !in existingSpoolIds) {
                        error("Restore ${target.name} before logging a new print to it.")
                    }
                }

                val incomingIds = records.map { it.id }.toSet()
                existingRows.filter { it.id !in incomingIds }.forEach { removed ->
                    printDao.deleteById(removed.id)
                }

                records.forEach { record ->
                    val previous = existingById[record.id]
                    val normalized =
                        if (previous == null) {
                            record.copy(
                                amsPrintId = amsPrintId,
                                updatedAt = instant,
                                revision = 1,
                            )
                        } else {
                            record.copy(
                                amsPrintId = amsPrintId,
                                createdAt = previous.createdAt,
                                updatedAt = instant,
                                revision = previous.revision + 1,
                            )
                        }
                    printDao.upsert(normalized.toEntity())
                }
            }
        }
        onMutation()
    }

    suspend fun deleteAmsPrint(amsPrintId: String) {
        var deleted = false
        writeMutex.withLock {
            database.withTransaction {
                if (printDao.findByAmsPrintId(amsPrintId).isNotEmpty()) {
                    printDao.deleteByAmsPrintId(amsPrintId)
                    deleted = true
                }
            }
        }
        if (deleted) onMutation()
    }

    /** Reads all tables in one transaction for a consistent export snapshot. */
    suspend fun snapshot(): InventorySnapshot =
        database.withTransaction {
            InventorySnapshot(
                spools = spoolDao.getAll().map { it.toDomain() },
                prints = printDao.getAll().map { it.toDomain() },
                adjustments = adjustmentDao.getAll().map { it.toDomain() },
                amsGroups = amsGroupDao.getAll().map { it.toDomain() },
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
                val groupRevisions = amsGroupDao.revisions()
                amsGroupDao.deleteAll()
                adjustmentDao.deleteAll()
                printDao.deleteAll()
                spoolDao.deleteAll()
                spoolDao.insertAll(snapshot.spools.map { it.copy(revision = (spoolRevisions[it.id] ?: 0L) + 1).toEntity() })
                printDao.insertAll(snapshot.prints.map { it.copy(revision = (printRevisions[it.id] ?: 0L) + 1).toEntity() })
                adjustmentDao.insertAll(snapshot.adjustments.map { it.copy(revision = (adjustmentRevisions[it.id] ?: 0L) + 1).toEntity() })
                amsGroupDao.insertAll(snapshot.amsGroups.map { it.copy(revision = (groupRevisions[it.id] ?: 0L) + 1).toEntity() })
            }
        }
        onMutation()
    }

    /** Atomically adds or updates spools imported from CSV while preserving prints and adjustments. */
    suspend fun importSpools(spools: List<Spool>) {
        spools.forEach { spool ->
            spool.validationError()?.let { throw IllegalArgumentException("Spool ${spool.name}: $it") }
        }
        if (spools.isEmpty()) return
        writeMutex.withLock {
            database.withTransaction {
                val existingRevisions = spoolDao.revisions()
                val instant = now()
                spools.forEach { incoming ->
                    val existing = spoolDao.findById(incoming.id)?.toDomain()
                    val nextRevision = (existingRevisions[incoming.id] ?: 0L) + 1L
                    val toSave =
                        if (existing != null) {
                            incoming.copy(
                                createdAt = existing.createdAt,
                                updatedAt = instant,
                                revision = nextRevision,
                            )
                        } else {
                            incoming.copy(
                                updatedAt = incoming.updatedAt,
                                revision = nextRevision,
                            )
                        }
                    spoolDao.upsert(toSave.toEntity())
                }
            }
        }
        onMutation()
    }
}
