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
import com.spoolbook.app.domain.PrintRecord
import com.spoolbook.app.domain.Spool
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class InventorySnapshot(
    val spools: List<Spool>,
    val prints: List<PrintRecord>,
    val adjustments: List<AdjustmentRecord>,
)

private fun SpoolEntity.toDomain() = Spool(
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
)

private fun Spool.toEntity() = SpoolEntity(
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
)

private fun PrintEntity.toDomain() = PrintRecord(
    id = id,
    spoolId = spoolId,
    projectName = projectName,
    quantity = quantity,
    gramsPerItem = gramsPerItem,
    printedAt = Instant.parse(printedAt),
    notes = notes,
    createdAt = Instant.parse(createdAt),
    updatedAt = Instant.parse(updatedAt),
)

private fun PrintRecord.toEntity() = PrintEntity(
    id = id,
    spoolId = spoolId,
    projectName = projectName,
    quantity = quantity,
    gramsPerItem = gramsPerItem,
    printedAt = printedAt.toString(),
    notes = notes,
    createdAt = createdAt.toString(),
    updatedAt = updatedAt.toString(),
)

private fun AdjustmentEntity.toDomain() = AdjustmentRecord(
    id = id,
    spoolId = spoolId,
    kind = AdjustmentKind.fromWire(kind) ?: AdjustmentKind.REMOVE,
    amountG = amountG,
    reason = reason,
    adjustedAt = Instant.parse(adjustedAt),
    notes = notes,
    createdAt = Instant.parse(createdAt),
    updatedAt = Instant.parse(updatedAt),
)

private fun AdjustmentRecord.toEntity() = AdjustmentEntity(
    id = id,
    spoolId = spoolId,
    kind = kind.wire,
    amountG = amountG,
    reason = reason,
    adjustedAt = adjustedAt.toString(),
    notes = notes,
    createdAt = createdAt.toString(),
    updatedAt = updatedAt.toString(),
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

    val spools: Flow<List<Spool>> = spoolDao.observeAll().map { rows -> rows.map { it.toDomain() } }
    val prints: Flow<List<PrintRecord>> = printDao.observeAll().map { rows -> rows.map { it.toDomain() } }
    val adjustments: Flow<List<AdjustmentRecord>> = adjustmentDao.observeAll().map { rows -> rows.map { it.toDomain() } }
    val inventory: Flow<InventorySnapshot> = combine(spools, prints, adjustments) { s, p, a ->
        InventorySnapshot(s, p, a)
    }

    fun newId(): String = newId.invoke()
    fun now(): Instant = now.invoke()

    suspend fun saveSpool(spool: Spool) {
        database.withTransaction { spoolDao.upsert(spool.toEntity()) }
        onMutation()
    }

    suspend fun setArchived(spoolId: String, archived: Boolean) {
        database.withTransaction {
            val current = requireNotNull(spoolDao.findById(spoolId)) { "Filament not found." }.toDomain()
            val instant = now()
            spoolDao.upsert(
                current.copy(archivedAt = if (archived) instant else null, updatedAt = instant).toEntity(),
            )
        }
        onMutation()
    }

    /** Deletes a spool and, through the foreign-key cascades, its prints and adjustments. */
    suspend fun deleteSpool(spoolId: String) {
        database.withTransaction { spoolDao.deleteById(spoolId) }
        onMutation()
    }

    suspend fun savePrint(print: PrintRecord) {
        database.withTransaction { printDao.upsert(print.toEntity()) }
        onMutation()
    }

    suspend fun deletePrint(id: String) {
        database.withTransaction { printDao.deleteById(id) }
        onMutation()
    }

    suspend fun saveAdjustment(adjustment: AdjustmentRecord) {
        database.withTransaction { adjustmentDao.upsert(adjustment.toEntity()) }
        onMutation()
    }

    suspend fun deleteAdjustment(id: String) {
        database.withTransaction { adjustmentDao.deleteById(id) }
        onMutation()
    }

    /** Reads all three tables in one transaction for a consistent export snapshot. */
    suspend fun snapshot(): InventorySnapshot = database.withTransaction {
        InventorySnapshot(
            spools = spoolDao.getAll().map { it.toDomain() },
            prints = printDao.getAll().map { it.toDomain() },
            adjustments = adjustmentDao.getAll().map { it.toDomain() },
        )
    }

    /** Atomically replaces everything. Any exception rolls the transaction back. */
    suspend fun replaceAll(snapshot: InventorySnapshot) {
        database.withTransaction {
            adjustmentDao.deleteAll()
            printDao.deleteAll()
            spoolDao.deleteAll()
            spoolDao.insertAll(snapshot.spools.map { it.toEntity() })
            printDao.insertAll(snapshot.prints.map { it.toEntity() })
            adjustmentDao.insertAll(snapshot.adjustments.map { it.toEntity() })
        }
        onMutation()
    }
}
