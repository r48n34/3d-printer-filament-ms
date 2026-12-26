package com.spoolbook.app.backup

import com.spoolbook.app.data.InventorySnapshot
import com.spoolbook.app.domain.AdjustmentKind
import com.spoolbook.app.domain.AdjustmentRecord
import com.spoolbook.app.domain.AmsGroup
import com.spoolbook.app.domain.FilamentMaterial
import com.spoolbook.app.domain.InventoryLimits
import com.spoolbook.app.domain.PrintRecord
import com.spoolbook.app.domain.Spool
import com.spoolbook.app.domain.normalizeLabels
import com.spoolbook.app.domain.validationError
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime

const val MAX_BACKUP_CHARACTERS = 25 * 1024 * 1024

@Serializable
data class SpoolDto(
    val id: String? = null,
    val name: String? = null,
    val initialWeightG: Double? = null,
    val material: String? = null,
    val customMaterial: String? = null,
    val color: String? = null,
    val brand: String? = null,
    val labels: List<String>? = null,
    val purchaseDate: String? = null,
    val purchasePrice: Double? = null,
    val purchaseCurrency: String? = null,
    val notes: String? = null,
    val archivedAt: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class PrintDto(
    val id: String? = null,
    val spoolId: String? = null,
    val projectName: String? = null,
    val quantity: Int? = null,
    val gramsPerItem: Double? = null,
    val printedAt: String? = null,
    val notes: String? = null,
    val amsPrintId: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class AmsGroupDto(
    val id: String? = null,
    val name: String? = null,
    val spoolIds: List<String>? = null,
    val notes: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class AdjustmentDto(
    val id: String? = null,
    val spoolId: String? = null,
    val kind: String? = null,
    val amountG: Double? = null,
    val reason: String? = null,
    val adjustedAt: String? = null,
    val notes: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class BackupDto(
    val app: String? = null,
    val version: Int? = null,
    val exportedAt: String? = null,
    val spools: List<SpoolDto>? = null,
    val prints: List<PrintDto>? = null,
    val adjustments: List<AdjustmentDto>? = null,
    val amsGroups: List<AmsGroupDto>? = null,
)

data class ValidatedBackup(
    val snapshot: InventorySnapshot,
    val exportedAt: Instant,
)

data class BackupPreview(
    val exportedAt: Instant,
    val spoolCount: Int,
    val activeSpoolCount: Int,
    val archivedSpoolCount: Int,
    val printCount: Int,
    val adjustmentCount: Int,
)

sealed interface BackupParseResult {
    data class Valid(
        val backup: ValidatedBackup,
    ) : BackupParseResult

    data class Invalid(
        val message: String,
    ) : BackupParseResult
}

fun ValidatedBackup.preview(): BackupPreview =
    BackupPreview(
        exportedAt = exportedAt,
        spoolCount = snapshot.spools.size,
        activeSpoolCount = snapshot.spools.count { it.archivedAt == null },
        archivedSpoolCount = snapshot.spools.count { it.archivedAt != null },
        printCount = snapshot.prints.size,
        adjustmentCount = snapshot.adjustments.size,
    )

object BackupCodec {
    private const val INVALID_BACKUP = "This file isn't a valid Spoolbook backup."
    private val PLAIN_VALIDATION_MESSAGES =
        setOf(
            "This file isn't a Spoolbook backup.",
            "This backup version isn't supported.",
            "The backup is missing spools.",
            "The backup is missing prints.",
            "The backup is missing adjustments.",
            "The spool list contains duplicate IDs.",
            "The print history contains duplicate IDs.",
            "The adjustment list contains duplicate IDs.",
            "The backup contains history for a missing spool.",
        )

    @OptIn(ExperimentalSerializationApi::class)
    private val json =
        Json {
            ignoreUnknownKeys = true
            explicitNulls = false
            encodeDefaults = true
            prettyPrint = true
            prettyPrintIndent = "  "
        }

    fun encode(
        snapshot: InventorySnapshot,
        exportedAt: Instant,
    ): String {
        snapshot.validationError()?.let {
            throw IllegalArgumentException("This inventory contains data outside the supported range. $it")
        }
        val dto =
            BackupDto(
                app = "spoolbook",
                version = 1,
                exportedAt = exportedAt.toString(),
                spools =
                    snapshot.spools.map { spool ->
                        SpoolDto(
                            id = spool.id,
                            name = spool.name,
                            initialWeightG = spool.initialWeightG,
                            material = spool.material?.label,
                            customMaterial = spool.customMaterial,
                            color = spool.color,
                            brand = spool.brand,
                            labels = spool.labels.takeIf { it.isNotEmpty() },
                            purchaseDate = spool.purchaseDate?.toString(),
                            purchasePrice = spool.purchasePrice,
                            purchaseCurrency = null,
                            notes = spool.notes,
                            archivedAt = spool.archivedAt?.toString(),
                            createdAt = spool.createdAt.toString(),
                            updatedAt = spool.updatedAt.toString(),
                        )
                    },
                prints =
                    snapshot.prints.map { print ->
                        PrintDto(
                            id = print.id,
                            spoolId = print.spoolId,
                            projectName = print.projectName,
                            quantity = print.quantity,
                            gramsPerItem = print.gramsPerItem,
                            printedAt = print.printedAt.toString(),
                            notes = print.notes,
                            amsPrintId = print.amsPrintId,
                            createdAt = print.createdAt.toString(),
                            updatedAt = print.updatedAt.toString(),
                        )
                    },
                adjustments =
                    snapshot.adjustments.map { adjustment ->
                        AdjustmentDto(
                            id = adjustment.id,
                            spoolId = adjustment.spoolId,
                            kind = adjustment.kind.wire,
                            amountG = adjustment.amountG,
                            reason = adjustment.reason,
                            adjustedAt = adjustment.adjustedAt.toString(),
                            notes = adjustment.notes,
                            createdAt = adjustment.createdAt.toString(),
                            updatedAt = adjustment.updatedAt.toString(),
                        )
                    },
                amsGroups =
                    snapshot.amsGroups
                        .takeIf { it.isNotEmpty() }
                        ?.map { group ->
                            AmsGroupDto(
                                id = group.id,
                                name = group.name,
                                spoolIds = group.spoolIds,
                                notes = group.notes,
                                createdAt = group.createdAt.toString(),
                                updatedAt = group.updatedAt.toString(),
                            )
                        },
            )
        val text = json.encodeToString(dto)
        require(text.length <= MAX_BACKUP_CHARACTERS) { "This inventory exceeds the backup import limit." }
        return text
    }

    fun parse(source: String): BackupParseResult {
        if (source.length > MAX_BACKUP_CHARACTERS) {
            return BackupParseResult.Invalid("This backup is too large to import.")
        }
        val root =
            try {
                json.parseToJsonElement(source)
            } catch (_: Exception) {
                return BackupParseResult.Invalid("This file is not valid JSON.")
            }
        if (root !is JsonObject) {
            return BackupParseResult.Invalid("This file isn't a Spoolbook backup.")
        }
        rejectExplicitNulls(root, TOP_LEVEL_OPTIONAL)?.let { return BackupParseResult.Invalid(it) }
        val dto =
            try {
                json.decodeFromJsonElement<BackupDto>(root)
            } catch (_: SerializationException) {
                return BackupParseResult.Invalid(INVALID_BACKUP)
            } catch (_: IllegalArgumentException) {
                return BackupParseResult.Invalid(INVALID_BACKUP)
            }
        return try {
            val result = validate(dto, root)
            if (result is BackupParseResult.Invalid && result.message !in PLAIN_VALIDATION_MESSAGES) {
                BackupParseResult.Invalid(INVALID_BACKUP)
            } else {
                result
            }
        } catch (error: InvalidBackup) {
            invalid(INVALID_BACKUP)
        }
    }

    private val TOP_LEVEL_OPTIONAL = setOf("amsGroups")
    private val SPOOL_OPTIONAL =
        setOf(
            "material",
            "customMaterial",
            "color",
            "brand",
            "labels",
            "purchaseDate",
            "purchasePrice",
            "purchaseCurrency",
            "notes",
            "archivedAt",
        )
    private val PRINT_OPTIONAL = setOf("notes", "amsPrintId")
    private val ADJUSTMENT_OPTIONAL = setOf("notes")
    private val AMS_GROUP_OPTIONAL = setOf("notes")

    private fun rejectExplicitNulls(
        obj: JsonObject,
        optionalKeys: Set<String>,
    ): String? {
        // Known optional keys must be omitted, not null: the web backup contract uses optional strings.
        for (key in optionalKeys) {
            if (obj.containsKey(key) && obj[key] is JsonNull) {
                return "Optional field '$key' must be omitted rather than null."
            }
        }
        return null
    }

    private fun validate(
        dto: BackupDto,
        root: JsonObject,
    ): BackupParseResult {
        if (dto.app != "spoolbook") return invalid("This file isn't a Spoolbook backup.")
        if (dto.version != 1) return invalid("This backup version isn't supported.")
        val exportedAt =
            parseInstant(dto.exportedAt)
                ?: return invalid("exportedAt must be a valid ISO-8601 timestamp.")
        val spoolDtos = dto.spools ?: return invalid("The backup is missing spools.")
        val printDtos = dto.prints ?: return invalid("The backup is missing prints.")
        val adjustmentDtos = dto.adjustments ?: return invalid("The backup is missing adjustments.")
        val rawArrays =
            mapOf(
                "spools" to spoolDtos,
                "prints" to printDtos,
                "adjustments" to adjustmentDtos,
            )
        @Suppress("UNCHECKED_CAST")
        for ((name, items) in rawArrays) {
            val raw = root[name] as? kotlinx.serialization.json.JsonArray ?: continue
            items.forEachIndexed { index, _ ->
                val item = raw.getOrNull(index) as? JsonObject ?: return invalid("$name[$index] must be an object.")
                val optional =
                    when (name) {
                        "spools" -> SPOOL_OPTIONAL
                        else -> PRINT_OPTIONAL
                    }
                rejectExplicitNulls(item, optional)?.let { return invalid("$name[$index]: $it") }
            }
        }

        val spools = ArrayList<Spool>(spoolDtos.size)
        spoolDtos.forEachIndexed { index, dtoSpool ->
            val prefix = "Spool ${index + 1}"
            val id = required(dtoSpool.id, prefix, "id")
            val name = required(dtoSpool.name, prefix, "name")
            val weight = dtoSpool.initialWeightG
            if (weight == null ||
                !weight.isFinite() ||
                weight < InventoryLimits.MIN_MEASURABLE_G ||
                weight > InventoryLimits.MAX_WEIGHT_G
            ) {
                return invalid("$prefix: initialWeightG must be positive.")
            }
            val material =
                if (dtoSpool.material == null) {
                    null
                } else {
                    FilamentMaterial.fromWire(dtoSpool.material) ?: return invalid("$prefix: unknown material '${dtoSpool.material}'.")
                }
            val price = dtoSpool.purchasePrice
            if (price != null && (!price.isFinite() || price < 0.0 || price > InventoryLimits.MAX_PRICE)) {
                return invalid("$prefix: purchasePrice must be nonnegative.")
            }
            val purchaseDate =
                dtoSpool.purchaseDate?.let {
                    parsePurchaseDate(it) ?: return invalid("$prefix: purchaseDate must be a valid date (YYYY-MM-DD).")
                }
            val archivedAt =
                dtoSpool.archivedAt?.let {
                    parseInstant(it)
                        ?: return invalid("$prefix: archivedAt must be a valid ISO-8601 timestamp.")
                }
            val createdAt = parseInstant(dtoSpool.createdAt) ?: return invalid("$prefix: createdAt must be a valid ISO-8601 timestamp.")
            val updatedAt = parseInstant(dtoSpool.updatedAt) ?: return invalid("$prefix: updatedAt must be a valid ISO-8601 timestamp.")
            spools +=
                Spool(
                    id = id,
                    name = name,
                    initialWeightG = weight,
                    material = material,
                    customMaterial = dtoSpool.customMaterial,
                    color = dtoSpool.color,
                    brand = dtoSpool.brand,
                    labels = normalizeLabels(dtoSpool.labels.orEmpty()),
                    purchaseDate = purchaseDate,
                    purchasePrice = price,
                    purchaseCurrency = dtoSpool.purchaseCurrency,
                    notes = dtoSpool.notes,
                    archivedAt = archivedAt,
                    createdAt = createdAt,
                    updatedAt = updatedAt,
                )
        }
        val prints = ArrayList<PrintRecord>(printDtos.size)
        printDtos.forEachIndexed { index, dtoPrint ->
            val prefix = "Print ${index + 1}"
            val id = required(dtoPrint.id, prefix, "id")
            val spoolId = required(dtoPrint.spoolId, prefix, "spoolId")
            val project = required(dtoPrint.projectName, prefix, "projectName")
            val quantity = dtoPrint.quantity
            if (quantity == null || quantity !in 1..InventoryLimits.MAX_QUANTITY) {
                return invalid("$prefix: quantity must be a positive whole number.")
            }
            val grams = dtoPrint.gramsPerItem
            if (grams == null ||
                !grams.isFinite() ||
                grams < InventoryLimits.MIN_MEASURABLE_G ||
                grams > InventoryLimits.MAX_WEIGHT_G
            ) {
                return invalid("$prefix: gramsPerItem must be positive.")
            }
            val printedAt = parseInstant(dtoPrint.printedAt) ?: return invalid("$prefix: printedAt must be a valid ISO-8601 timestamp.")
            val createdAt = parseInstant(dtoPrint.createdAt) ?: return invalid("$prefix: createdAt must be a valid ISO-8601 timestamp.")
            val updatedAt = parseInstant(dtoPrint.updatedAt) ?: return invalid("$prefix: updatedAt must be a valid ISO-8601 timestamp.")
            prints +=
                PrintRecord(
                    id = id,
                    spoolId = spoolId,
                    projectName = project,
                    quantity = quantity,
                    gramsPerItem = grams,
                    printedAt = printedAt,
                    notes = dtoPrint.notes,
                    createdAt = createdAt,
                    updatedAt = updatedAt,
                    amsPrintId = dtoPrint.amsPrintId?.takeIf { it.isNotBlank() },
                )
        }
        val adjustments = ArrayList<AdjustmentRecord>(adjustmentDtos.size)
        adjustmentDtos.forEachIndexed { index, dtoAdjustment ->
            val prefix = "Adjustment ${index + 1}"
            val id = required(dtoAdjustment.id, prefix, "id")
            val spoolId = required(dtoAdjustment.spoolId, prefix, "spoolId")
            val kind = AdjustmentKind.fromWire(dtoAdjustment.kind.orEmpty()) ?: return invalid("$prefix: kind must be add, remove, or set.")
            val amount = dtoAdjustment.amountG
            if (amount == null || !amount.isFinite() || amount > InventoryLimits.MAX_AMOUNT_G) {
                return invalid("$prefix: amountG must be nonnegative.")
            }
            if (kind == AdjustmentKind.SET) {
                if (amount < 0.0) return invalid("$prefix: amountG must be nonnegative.")
            } else if (amount < InventoryLimits.MIN_MEASURABLE_G) {
                return invalid("$prefix: amountG must be positive.")
            }
            val reason = required(dtoAdjustment.reason, prefix, "reason")
            val adjustedAt =
                parseInstant(dtoAdjustment.adjustedAt) ?: return invalid("$prefix: adjustedAt must be a valid ISO-8601 timestamp.")
            val createdAt =
                parseInstant(dtoAdjustment.createdAt) ?: return invalid("$prefix: createdAt must be a valid ISO-8601 timestamp.")
            val updatedAt =
                parseInstant(dtoAdjustment.updatedAt) ?: return invalid("$prefix: updatedAt must be a valid ISO-8601 timestamp.")
            adjustments += AdjustmentRecord(id, spoolId, kind, amount, reason, adjustedAt, dtoAdjustment.notes, createdAt, updatedAt)
        }
        val amsGroupDtos = dto.amsGroups.orEmpty()
        val amsGroups = ArrayList<AmsGroup>(amsGroupDtos.size)
        val rawGroups = root["amsGroups"] as? kotlinx.serialization.json.JsonArray
        amsGroupDtos.forEachIndexed { index, dtoGroup ->
            val rawItem = rawGroups?.getOrNull(index) as? JsonObject
            if (rawItem != null) {
                rejectExplicitNulls(rawItem, AMS_GROUP_OPTIONAL)?.let { return invalid("amsGroups[$index]: $it") }
            }
            val prefix = "AMS group ${index + 1}"
            val id = required(dtoGroup.id, prefix, "id")
            val name = required(dtoGroup.name, prefix, "name")
            val spoolIds =
                dtoGroup.spoolIds
                    ?.filter { it.isNotBlank() }
                    ?.distinct()
                    .orEmpty()
            if (spoolIds.isEmpty()) return invalid("$prefix: spoolIds must not be empty.")
            val createdAt = parseInstant(dtoGroup.createdAt) ?: return invalid("$prefix: createdAt must be a valid ISO-8601 timestamp.")
            val updatedAt = parseInstant(dtoGroup.updatedAt) ?: return invalid("$prefix: updatedAt must be a valid ISO-8601 timestamp.")
            amsGroups +=
                AmsGroup(
                    id = id,
                    name = name,
                    spoolIds = spoolIds,
                    notes = dtoGroup.notes,
                    createdAt = createdAt,
                    updatedAt = updatedAt,
                )
        }
        if (spools.map { it.id }.toSet().size != spools.size) return invalid("The spool list contains duplicate IDs.")
        if (prints.map { it.id }.toSet().size != prints.size) return invalid("The print history contains duplicate IDs.")
        if (adjustments.map { it.id }.toSet().size != adjustments.size) return invalid("The adjustment list contains duplicate IDs.")
        if (amsGroups.map { it.id }.toSet().size != amsGroups.size) return invalid("The AMS group list contains duplicate IDs.")
        val spoolIds = spools.map { it.id }.toSet()
        if (prints.any { it.spoolId !in spoolIds } || adjustments.any { it.spoolId !in spoolIds }) {
            return invalid("The backup contains history for a missing spool.")
        }
        val snapshot = InventorySnapshot(spools, prints, adjustments, amsGroups)
        snapshot.validationError()?.let { return invalid(it) }
        return BackupParseResult.Valid(ValidatedBackup(snapshot, exportedAt))
    }

    private class InvalidBackup(
        message: String,
    ) : RuntimeException(message)

    private fun invalid(message: String): BackupParseResult.Invalid = BackupParseResult.Invalid(message)

    private fun required(
        value: String?,
        prefix: String,
        field: String,
    ): String {
        if (value.isNullOrEmpty()) throw InvalidBackup("$prefix: $field is required.")
        return value
    }

    private fun parseInstant(value: String?): Instant? {
        if (value.isNullOrEmpty()) return null
        return try {
            OffsetDateTime.parse(value).toInstant()
        } catch (_: Exception) {
            null
        }
    }

    private fun parsePurchaseDate(value: String): LocalDate? =
        try {
            LocalDate.parse(value)
        } catch (_: Exception) {
            // Web backups may carry the purchase date as a full ISO-8601
            // timestamp (for example "2026-10-02T00:00:00.000Z").
            try {
                OffsetDateTime.parse(value).toLocalDate()
            } catch (_: Exception) {
                null
            }
        }
}
