package com.spoolbook.app.ui.forms

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import com.spoolbook.app.domain.AdjustmentKind
import com.spoolbook.app.domain.AdjustmentRecord
import com.spoolbook.app.domain.FilamentMaterial
import com.spoolbook.app.domain.InventoryLimits
import com.spoolbook.app.domain.PrintRecord
import com.spoolbook.app.domain.Spool
import com.spoolbook.app.domain.isValidHexColor
import com.spoolbook.app.domain.normalizeLabels
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

private val decimalInput = Regex("^[+-]?(\\d+(\\.\\d*)?|\\.\\d+)$")

private val wholeNumberInput = Regex("^[+-]?\\d+$")

/** Accepts both dot and comma decimal marks from the numeric keyboard. */
fun parseDecimalInput(raw: String): Double? {
    val text = raw.trim().replace(',', '.')
    if (!decimalInput.matches(text)) return null
    return text.toDoubleOrNull()?.takeIf { it.isFinite() }
}

fun parseWholeNumberInput(raw: String): Int? {
    val text = raw.trim()
    if (!wholeNumberInput.matches(text)) return null
    return text.toIntOrNull()
}

fun String.trimToNull(): String? = trim().takeIf { it.isNotEmpty() }

fun Instant.toLocalParts(zone: ZoneId = ZoneId.systemDefault()): Triple<LocalDate, Int, Int> {
    val local = atZone(zone)
    return Triple(local.toLocalDate(), local.hour, local.minute)
}

fun localDateTimeToInstant(
    date: LocalDate,
    hour: Int,
    minute: Int,
    zone: ZoneId = ZoneId.systemDefault(),
    original: Instant? = null,
): Instant {
    // The picker only shows minutes. Preserve seconds and the original offset during a DST overlap.
    if (original != null && original.toLocalParts(zone) == Triple(date, hour, minute)) return original
    return date.atTime(hour, minute).atZone(zone).toInstant()
}

data class SpoolDraft(
    val name: String = "",
    val initialWeightG: String = "1000",
    val material: FilamentMaterial? = FilamentMaterial.PETG,
    val customMaterial: String = "",
    val color: String = "",
    val brand: String = "",
    val labels: List<String> = emptyList(),
    val purchaseDate: LocalDate? = null,
    val purchasePrice: String = "",
    val notes: String = "",
    val recordId: String = "",
    val createdAt: Instant? = null,
    val baseRevision: Long? = null,
)

fun Spool.toDraft(): SpoolDraft =
    SpoolDraft(
        name = name,
        initialWeightG = formatNumberForInput(initialWeightG),
        material = material,
        customMaterial = customMaterial.orEmpty(),
        color = color.orEmpty(),
        brand = brand.orEmpty(),
        labels = labels,
        purchaseDate = purchaseDate,
        purchasePrice = purchasePrice?.let(::formatNumberForInput).orEmpty(),
        notes = notes.orEmpty(),
        baseRevision = revision,
    )

fun formatNumberForInput(value: Double): String = value.toBigDecimal().stripTrailingZeros().toPlainString()

data class SpoolErrors(
    val name: String? = null,
    val initialWeightG: String? = null,
    val customMaterial: String? = null,
    val color: String? = null,
    val purchasePrice: String? = null,
) {
    val hasErrors: Boolean
        get() = listOf(name, initialWeightG, customMaterial, color, purchasePrice).any { it != null }
}

fun SpoolDraft.validate(): SpoolErrors {
    val price = parseDecimalInput(purchasePrice)
    return SpoolErrors(
        name = if (name.trim().isEmpty()) "Enter a spool name." else null,
        initialWeightG =
            when (val weight = parseDecimalInput(initialWeightG)) {
                null -> "Enter a starting weight in grams."
                else ->
                    when {
                        weight < InventoryLimits.MIN_MEASURABLE_G -> "Starting weight must be at least 0.001 g."
                        weight > InventoryLimits.MAX_WEIGHT_G -> "Starting weight is too large."
                        else -> null
                    }
            },
        customMaterial =
            if (material == FilamentMaterial.OTHER && customMaterial.trim().isEmpty()) {
                "Enter the material name."
            } else {
                null
            },
        color = if (color.isBlank() || isValidHexColor(color)) null else "Use a hex color like #2F7D5B.",
        purchasePrice =
            when {
                purchasePrice.isBlank() -> null
                price == null -> "Enter a valid price."
                price > InventoryLimits.MAX_PRICE -> "Price is too large."
                price < 0.0 -> "Price cannot be negative."
                else -> null
            },
    )
}

fun SpoolDraft.toSpool(
    existing: Spool?,
    now: Instant,
    newId: String,
): Spool {
    val weight = requireNotNull(parseDecimalInput(initialWeightG))
    val materialValue = material
    return Spool(
        id = existing?.id ?: recordId.ifBlank { newId },
        name = name.trim(),
        initialWeightG = weight,
        material = materialValue,
        customMaterial = if (materialValue == FilamentMaterial.OTHER) customMaterial.trimToNull() else null,
        color = color.trimToNull(),
        brand = brand.trimToNull(),
        labels = normalizeLabels(labels),
        purchaseDate = purchaseDate,
        purchasePrice = if (purchasePrice.isBlank()) null else parseDecimalInput(purchasePrice),
        purchaseCurrency = null,
        notes = notes.trimToNull(),
        archivedAt = existing?.archivedAt,
        createdAt = existing?.createdAt ?: createdAt ?: now,
        updatedAt = now,
        revision = existing?.let { requireNotNull(baseRevision) { "A spool edit needs its base revision." } } ?: 1,
    )
}

data class PrintDraft(
    val spoolId: String = "",
    val projectName: String = "",
    val quantity: String = "1",
    val gramsPerItem: String = "",
    val date: LocalDate = LocalDate.now(),
    val hour: Int = 12,
    val minute: Int = 0,
    val notes: String = "",
    val recordId: String = "",
    val createdAt: Instant? = null,
    val baseRevision: Long? = null,
)

fun PrintRecord.toDraft(zone: ZoneId = ZoneId.systemDefault()): PrintDraft {
    val (date, hour, minute) = printedAt.toLocalParts(zone)
    return PrintDraft(
        spoolId = spoolId,
        projectName = projectName,
        quantity = quantity.toString(),
        gramsPerItem = formatNumberForInput(gramsPerItem),
        date = date,
        hour = hour,
        minute = minute,
        notes = notes.orEmpty(),
        baseRevision = revision,
    )
}

fun nowDraft(zone: ZoneId = ZoneId.systemDefault()): Triple<LocalDate, Int, Int> = Instant.now().toLocalParts(zone)

data class PrintErrors(
    val spoolId: String? = null,
    val projectName: String? = null,
    val quantity: String? = null,
    val gramsPerItem: String? = null,
) {
    val hasErrors: Boolean
        get() = listOf(spoolId, projectName, quantity, gramsPerItem).any { it != null }
}

fun PrintDraft.validate(): PrintErrors {
    val count = parseWholeNumberInput(quantity)
    return PrintErrors(
        spoolId = if (spoolId.isBlank()) "Choose a filament spool." else null,
        projectName = if (projectName.trim().isEmpty()) "Enter what you printed." else null,
        quantity =
            when {
                count == null -> "Use a whole number."
                count <= 0 -> "Quantity must be at least 1."
                count > InventoryLimits.MAX_QUANTITY -> "Quantity is too large."
                else -> null
            },
        gramsPerItem =
            when (val grams = parseDecimalInput(gramsPerItem)) {
                null -> "Enter grams per item."
                else ->
                    when {
                        grams < InventoryLimits.MIN_MEASURABLE_G -> "Grams per item must be at least 0.001 g."
                        grams > InventoryLimits.MAX_WEIGHT_G -> "Grams per item is too large."
                        else -> null
                    }
            },
    )
}

fun PrintDraft.toPrint(
    existing: PrintRecord?,
    now: Instant,
    newId: String,
    zone: ZoneId = ZoneId.systemDefault(),
): PrintRecord =
    PrintRecord(
        id = existing?.id ?: recordId.ifBlank { newId },
        spoolId = spoolId,
        projectName = projectName.trim(),
        quantity = requireNotNull(parseWholeNumberInput(quantity)),
        gramsPerItem = requireNotNull(parseDecimalInput(gramsPerItem)),
        printedAt = localDateTimeToInstant(date, hour, minute, zone, existing?.printedAt),
        notes = notes.trimToNull(),
        createdAt = existing?.createdAt ?: createdAt ?: now,
        updatedAt = now,
        revision = existing?.let { requireNotNull(baseRevision) { "A print edit needs its base revision." } } ?: 1,
    )

data class AdjustmentDraft(
    val spoolId: String = "",
    val kind: AdjustmentKind = AdjustmentKind.REMOVE,
    val amountG: String = "",
    val reason: String = "",
    val date: LocalDate = LocalDate.now(),
    val hour: Int = 12,
    val minute: Int = 0,
    val notes: String = "",
    val recordId: String = "",
    val createdAt: Instant? = null,
    val baseRevision: Long? = null,
)

fun AdjustmentRecord.toDraft(zone: ZoneId = ZoneId.systemDefault()): AdjustmentDraft {
    val (date, hour, minute) = adjustedAt.toLocalParts(zone)
    return AdjustmentDraft(
        spoolId = spoolId,
        kind = kind,
        amountG = formatNumberForInput(amountG),
        reason = reason,
        date = date,
        hour = hour,
        minute = minute,
        notes = notes.orEmpty(),
        baseRevision = revision,
    )
}

data class AdjustmentErrors(
    val spoolId: String? = null,
    val amountG: String? = null,
    val reason: String? = null,
) {
    val hasErrors: Boolean
        get() = listOf(spoolId, amountG, reason).any { it != null }
}

fun AdjustmentDraft.validate(): AdjustmentErrors {
    val amount = parseDecimalInput(amountG)
    return AdjustmentErrors(
        spoolId = if (spoolId.isBlank()) "Choose a filament spool." else null,
        amountG =
            when {
                amount == null -> if (kind == AdjustmentKind.SET) "Enter the actual remaining weight." else "Enter an amount in grams."
                kind == AdjustmentKind.SET && amount < 0.0 -> "Actual weight cannot be negative."
                amount > InventoryLimits.MAX_AMOUNT_G -> "Amount is too large."
                kind != AdjustmentKind.SET && amount < InventoryLimits.MIN_MEASURABLE_G -> "Amount must be at least 0.001 g."
                else -> null
            },
        reason = if (reason.trim().isEmpty()) "Add a reason for this adjustment." else null,
    )
}

fun AdjustmentDraft.toAdjustment(
    existing: AdjustmentRecord?,
    now: Instant,
    newId: String,
    zone: ZoneId = ZoneId.systemDefault(),
): AdjustmentRecord =
    AdjustmentRecord(
        id = existing?.id ?: recordId.ifBlank { newId },
        spoolId = spoolId,
        kind = kind,
        amountG = requireNotNull(parseDecimalInput(amountG)),
        reason = reason.trim(),
        adjustedAt = localDateTimeToInstant(date, hour, minute, zone, existing?.adjustedAt),
        notes = notes.trimToNull(),
        createdAt = existing?.createdAt ?: createdAt ?: now,
        updatedAt = now,
        revision = existing?.let { requireNotNull(baseRevision) { "An adjustment edit needs its base revision." } } ?: 1,
    )

fun percentForDisplay(value: Double): Int = value.roundToInt()

private const val NO_DATE = Long.MIN_VALUE

val SpoolDraftSaver: Saver<SpoolDraft, Any> =
    listSaver(
        save = {
            listOf(
                it.name,
                it.initialWeightG,
                it.material?.name.orEmpty(),
                it.customMaterial,
                it.color,
                it.brand,
                it.purchaseDate?.toEpochDay() ?: NO_DATE,
                it.purchasePrice,
                it.notes,
                it.recordId,
                it.createdAt?.epochSecond ?: NO_DATE,
                it.createdAt?.nano ?: 0,
                it.baseRevision ?: NO_DATE,
                it.labels,
            )
        },
        restore = {
            @Suppress("UNCHECKED_CAST")
            val restoredLabels = (it.getOrNull(13) as? List<*>)?.filterIsInstance<String>().orEmpty()
            SpoolDraft(
                name = it[0] as String,
                initialWeightG = it[1] as String,
                material = (it[2] as String).takeIf(String::isNotEmpty)?.let { name -> FilamentMaterial.valueOf(name) },
                customMaterial = it[3] as String,
                color = it[4] as String,
                brand = it[5] as String,
                labels = restoredLabels,
                purchaseDate = (it[6] as Long).takeIf { day -> day != NO_DATE }?.let(LocalDate::ofEpochDay),
                purchasePrice = it[7] as String,
                notes = it[8] as String,
                recordId = it.getOrNull(9) as? String ?: "",
                createdAt =
                    (it.getOrNull(10) as? Long)
                        ?.takeIf { seconds -> seconds != NO_DATE }
                        ?.let { seconds -> Instant.ofEpochSecond(seconds, (it.getOrNull(11) as? Int ?: 0).toLong()) },
                baseRevision = (it.getOrNull(12) as? Long)?.takeIf { revision -> revision != NO_DATE },
            )
        },
    )

val PrintDraftSaver: Saver<PrintDraft, Any> =
    listSaver(
        save = {
            listOf(
                it.spoolId,
                it.projectName,
                it.quantity,
                it.gramsPerItem,
                it.date.toEpochDay(),
                it.hour,
                it.minute,
                it.notes,
                it.recordId,
                it.createdAt?.epochSecond ?: NO_DATE,
                it.createdAt?.nano ?: 0,
                it.baseRevision ?: NO_DATE,
            )
        },
        restore = {
            PrintDraft(
                spoolId = it[0] as String,
                projectName = it[1] as String,
                quantity = it[2] as String,
                gramsPerItem = it[3] as String,
                date = LocalDate.ofEpochDay(it[4] as Long),
                hour = it[5] as Int,
                minute = it[6] as Int,
                notes = it[7] as String,
                recordId = it.getOrNull(8) as? String ?: "",
                createdAt =
                    (it.getOrNull(9) as? Long)
                        ?.takeIf { seconds -> seconds != NO_DATE }
                        ?.let { seconds -> Instant.ofEpochSecond(seconds, (it.getOrNull(10) as? Int ?: 0).toLong()) },
                baseRevision = (it.getOrNull(11) as? Long)?.takeIf { revision -> revision != NO_DATE },
            )
        },
    )

val AdjustmentDraftSaver: Saver<AdjustmentDraft, Any> =
    listSaver(
        save = {
            listOf(
                it.spoolId,
                it.kind.name,
                it.amountG,
                it.reason,
                it.date.toEpochDay(),
                it.hour,
                it.minute,
                it.notes,
                it.recordId,
                it.createdAt?.epochSecond ?: NO_DATE,
                it.createdAt?.nano ?: 0,
                it.baseRevision ?: NO_DATE,
            )
        },
        restore = {
            AdjustmentDraft(
                spoolId = it[0] as String,
                kind = AdjustmentKind.valueOf(it[1] as String),
                amountG = it[2] as String,
                reason = it[3] as String,
                date = LocalDate.ofEpochDay(it[4] as Long),
                hour = it[5] as Int,
                minute = it[6] as Int,
                notes = it[7] as String,
                recordId = it.getOrNull(8) as? String ?: "",
                createdAt =
                    (it.getOrNull(9) as? Long)
                        ?.takeIf { seconds -> seconds != NO_DATE }
                        ?.let { seconds -> Instant.ofEpochSecond(seconds, (it.getOrNull(10) as? Int ?: 0).toLong()) },
                baseRevision = (it.getOrNull(11) as? Long)?.takeIf { revision -> revision != NO_DATE },
            )
        },
    )
