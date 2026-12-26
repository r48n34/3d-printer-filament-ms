package com.spoolbook.app.domain

import java.time.Instant
import java.time.LocalDate

enum class FilamentMaterial(
    val label: String,
) {
    PLA("PLA"),
    PLA_PLUS("PLA+"),
    PLA_MATTE("PLA Matte"),
    PLA_SILK("PLA Silk"),
    PLA_CF("PLA-CF"),
    PETG("PETG"),
    PETG_CF("PETG-CF"),
    PCTG("PCTG"),
    TPU("TPU"),
    TPE("TPE"),
    ABS("ABS"),
    ASA("ASA"),
    NYLON_PA("Nylon (PA)"),
    PA_CF("PA-CF"),
    PC("PC"),
    HIPS("HIPS"),
    PVA("PVA"),
    PP("PP"),
    WOOD_FILL("Wood-fill"),
    OTHER("Other"),
    ;

    companion object {
        fun fromWire(value: String?): FilamentMaterial? = entries.firstOrNull { it.label == value || it.name == value }
    }
}

data class Spool(
    val id: String,
    val name: String,
    val initialWeightG: Double,
    val material: FilamentMaterial? = null,
    val customMaterial: String? = null,
    val color: String? = null,
    val brand: String? = null,
    val labels: List<String> = emptyList(),
    val purchaseDate: LocalDate? = null,
    val purchasePrice: Double? = null,
    val purchaseCurrency: String? = null,
    val notes: String? = null,
    val archivedAt: Instant? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
    /** Internal optimistic-concurrency version. It is deliberately not part of backups. */
    val revision: Long = 1,
)

data class PrintRecord(
    val id: String,
    val spoolId: String,
    val projectName: String,
    val quantity: Int,
    val gramsPerItem: Double,
    val printedAt: Instant,
    val notes: String? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
    val revision: Long = 1,
    val amsPrintId: String? = null,
)

data class AmsGroup(
    val id: String,
    val name: String,
    val spoolIds: List<String>,
    val notes: String? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
    val revision: Long = 1,
)

enum class AdjustmentKind(
    val wire: String,
) {
    ADD("add"),
    REMOVE("remove"),
    SET("set"),
    ;

    companion object {
        fun fromWire(value: String): AdjustmentKind? = entries.firstOrNull { it.wire == value }
    }
}

data class AdjustmentRecord(
    val id: String,
    val spoolId: String,
    val kind: AdjustmentKind,
    val amountG: Double,
    val reason: String,
    val adjustedAt: Instant,
    val notes: String? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
    val revision: Long = 1,
)

enum class EntryType { PRINT, ADJUSTMENT }

/** A print or adjustment in a common shape for timelines, filters, and calculations. */
data class ActivityItem(
    val id: String,
    val spoolId: String,
    val type: EntryType,
    val occurredAt: Instant,
    val createdAt: Instant,
    val updatedAt: Instant,
    val notes: String? = null,
    val projectName: String? = null,
    val quantity: Int? = null,
    val gramsPerItem: Double? = null,
    val adjustmentKind: AdjustmentKind? = null,
    val amountG: Double? = null,
    val reason: String? = null,
    /** Shared batch ID when this print belongs to a multi-color AMS print. */
    val amsPrintId: String? = null,
    /** Internal concurrency version; never exported in Spoolbook v1 backups. */
    val revision: Long = 1,
)

fun PrintRecord.toActivity() =
    ActivityItem(
        id = id,
        spoolId = spoolId,
        type = EntryType.PRINT,
        occurredAt = printedAt,
        createdAt = createdAt,
        updatedAt = updatedAt,
        notes = notes,
        projectName = projectName,
        quantity = quantity,
        gramsPerItem = gramsPerItem,
        amsPrintId = amsPrintId,
        revision = revision,
    )

fun AdjustmentRecord.toActivity() =
    ActivityItem(
        id = id,
        spoolId = spoolId,
        type = EntryType.ADJUSTMENT,
        occurredAt = adjustedAt,
        createdAt = createdAt,
        updatedAt = updatedAt,
        notes = notes,
        adjustmentKind = kind,
        amountG = amountG,
        reason = reason,
        revision = revision,
    )

data class LedgerLine(
    val activity: ActivityItem,
    val effectG: Double,
    val runningBalanceG: Double,
    val printTotalG: Double? = null,
    val estimatedCost: Double? = null,
)

data class SpoolLedger(
    val spoolId: String,
    val entries: List<LedgerLine>,
    val balanceG: Double,
    val totalPrintedG: Double,
    val printCount: Int,
    val adjustmentCount: Int,
    val estimatedCost: Double?,
)
