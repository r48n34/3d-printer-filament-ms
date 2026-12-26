package com.spoolbook.app.backup

import com.spoolbook.app.data.InventorySnapshot
import com.spoolbook.app.domain.FilamentMaterial
import com.spoolbook.app.domain.InventoryLimits
import com.spoolbook.app.domain.Spool
import com.spoolbook.app.domain.buildLedgers
import com.spoolbook.app.domain.isValidHexColor
import com.spoolbook.app.domain.normalizeLabels
import com.spoolbook.app.domain.roundTo
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.Locale
import java.util.UUID

data class CsvImportPreview(
    val spools: List<Spool>,
    val newCount: Int,
    val updateCount: Int,
)

sealed interface CsvParseResult {
    data class Valid(
        val spools: List<Spool>,
    ) : CsvParseResult

    data class Invalid(
        val message: String,
    ) : CsvParseResult
}

object CsvCodec {
    private val HEADERS =
        listOf(
            "id",
            "name",
            "initialWeightG",
            "remainingG",
            "material",
            "customMaterial",
            "color",
            "brand",
            "labels",
            "purchaseDate",
            "purchasePrice",
            "notes",
            "archivedAt",
            "createdAt",
            "updatedAt",
        )

    fun encode(snapshot: InventorySnapshot): String {
        val ledgers = buildLedgers(snapshot.spools, snapshot.prints, snapshot.adjustments)
        val out = StringBuilder()
        out.appendLine(HEADERS.joinToString(",") { escapeCsv(it) })
        for (spool in snapshot.spools) {
            val remainingG = ledgers[spool.id]?.balanceG ?: spool.initialWeightG
            val row =
                listOf(
                    spool.id,
                    spool.name,
                    formatNumber(spool.initialWeightG),
                    formatNumber(roundTo(remainingG, 2)),
                    spool.material?.label.orEmpty(),
                    spool.customMaterial.orEmpty(),
                    spool.color.orEmpty(),
                    spool.brand.orEmpty(),
                    spool.labels.joinToString("; "),
                    spool.purchaseDate?.toString().orEmpty(),
                    spool.purchasePrice?.let(::formatNumber).orEmpty(),
                    spool.notes.orEmpty(),
                    spool.archivedAt?.toString().orEmpty(),
                    spool.createdAt.toString(),
                    spool.updatedAt.toString(),
                )
            out.appendLine(row.joinToString(",") { escapeCsv(it) })
        }
        return out.toString()
    }

    fun parse(
        source: String,
        now: Instant = Instant.now(),
        newId: () -> String = { UUID.randomUUID().toString() },
    ): CsvParseResult {
        if (source.length > MAX_BACKUP_CHARACTERS) {
            return CsvParseResult.Invalid("This CSV file is too large to import.")
        }
        val cleanSource = source.removePrefix("\uFEFF")
        val rows =
            parseRows(cleanSource).filter { row -> row.any { it.isNotBlank() } }
        if (rows.isEmpty()) {
            return CsvParseResult.Invalid("This CSV file is empty.")
        }

        val headerIndex =
            rows
                .first()
                .mapIndexed { index, raw -> normalizeHeader(raw) to index }
                .toMap()

        val nameIdx = findHeader(headerIndex, "name", "spoolname", "spool")
        val weightIdx = findHeader(headerIndex, "initialweightg", "startingweightg", "startingweight", "weightg", "weight")
        if (nameIdx == null || weightIdx == null) {
            return CsvParseResult.Invalid("CSV header must include 'name' and 'initialWeightG' columns.")
        }

        val idIdx = findHeader(headerIndex, "id")
        val materialIdx = findHeader(headerIndex, "material")
        val customMaterialIdx = findHeader(headerIndex, "custommaterial")
        val colorIdx = findHeader(headerIndex, "color", "colour")
        val brandIdx = findHeader(headerIndex, "brand")
        val labelsIdx = findHeader(headerIndex, "labels", "tags", "label")
        val purchaseDateIdx = findHeader(headerIndex, "purchasedate", "purchased")
        val purchasePriceIdx = findHeader(headerIndex, "purchaseprice", "price")
        val notesIdx = findHeader(headerIndex, "notes", "note")
        val archivedAtIdx = findHeader(headerIndex, "archivedat")
        val createdAtIdx = findHeader(headerIndex, "createdat")
        val updatedAtIdx = findHeader(headerIndex, "updatedat")

        val dataRows = rows.drop(1)
        if (dataRows.isEmpty()) {
            return CsvParseResult.Invalid("This CSV file has no spool rows to import.")
        }

        val spools = ArrayList<Spool>(dataRows.size)
        val seenIds = HashSet<String>()

        dataRows.forEachIndexed { idx, row ->
            val lineNum = idx + 2
            val name = row.cell(nameIdx).trim()
            if (name.isEmpty()) {
                return CsvParseResult.Invalid("Row $lineNum is missing a spool name.")
            }

            val rawWeight = row.cell(weightIdx).trim().replace(',', '.')
            val weight = rawWeight.toDoubleOrNull()
            if (weight == null ||
                !weight.isFinite() ||
                weight < InventoryLimits.MIN_MEASURABLE_G ||
                weight > InventoryLimits.MAX_WEIGHT_G
            ) {
                return CsvParseResult.Invalid("Row $lineNum has an invalid starting weight.")
            }

            val id = idIdx?.let { row.cell(it).trim() }.orEmpty().ifEmpty { newId() }
            if (!seenIds.add(id)) {
                return CsvParseResult.Invalid("CSV contains duplicate spool ID '$id'.")
            }

            val rawMaterial = materialIdx?.let { row.cell(it).trim() }.orEmpty()
            val rawCustomMaterial = customMaterialIdx?.let { row.cell(it).trim() }.orEmpty()
            val (material, customMaterial) =
                when {
                    rawMaterial.isEmpty() -> null to null
                    else -> {
                        val matched = FilamentMaterial.fromWire(rawMaterial)
                        if (matched == FilamentMaterial.OTHER) {
                            FilamentMaterial.OTHER to rawCustomMaterial.ifEmpty { null }
                        } else if (matched != null) {
                            matched to null
                        } else {
                            FilamentMaterial.OTHER to rawMaterial
                        }
                    }
                }

            val rawColor = colorIdx?.let { row.cell(it).trim() }.orEmpty()
            if (rawColor.isNotEmpty() && !isValidHexColor(rawColor)) {
                return CsvParseResult.Invalid("Row $lineNum has an invalid hex color '$rawColor'.")
            }

            val brand = brandIdx?.let { row.cell(it).trim() }.orEmpty().ifEmpty { null }
            val labels =
                labelsIdx
                    ?.let { row.cell(it) }
                    ?.let { raw -> normalizeLabels(raw.split(";", "|")) }
                    .orEmpty()

            val rawDate = purchaseDateIdx?.let { row.cell(it).trim() }.orEmpty()
            val purchaseDate =
                if (rawDate.isEmpty()) {
                    null
                } else {
                    parseDate(rawDate) ?: return CsvParseResult.Invalid("Row $lineNum has an invalid purchase date '$rawDate'.")
                }

            val rawPrice = purchasePriceIdx?.let { row.cell(it).trim().replace(',', '.') }.orEmpty()
            val purchasePrice =
                if (rawPrice.isEmpty()) {
                    null
                } else {
                    val parsed = rawPrice.toDoubleOrNull()
                    if (parsed == null || !parsed.isFinite() || parsed < 0.0 || parsed > InventoryLimits.MAX_PRICE) {
                        return CsvParseResult.Invalid("Row $lineNum has an invalid price '$rawPrice'.")
                    }
                    parsed
                }

            val notes = notesIdx?.let { row.cell(it).trim() }.orEmpty().ifEmpty { null }

            val rawArchivedAt = archivedAtIdx?.let { row.cell(it).trim() }.orEmpty()
            val archivedAt =
                if (rawArchivedAt.isEmpty()) {
                    null
                } else {
                    parseInstant(rawArchivedAt)
                        ?: return CsvParseResult.Invalid("Row $lineNum has an invalid archivedAt timestamp.")
                }

            val rawCreatedAt = createdAtIdx?.let { row.cell(it).trim() }.orEmpty()
            val createdAt = if (rawCreatedAt.isEmpty()) now else parseInstant(rawCreatedAt) ?: now

            val rawUpdatedAt = updatedAtIdx?.let { row.cell(it).trim() }.orEmpty()
            val updatedAt = if (rawUpdatedAt.isEmpty()) now else parseInstant(rawUpdatedAt) ?: now

            spools +=
                Spool(
                    id = id,
                    name = name,
                    initialWeightG = weight,
                    material = material,
                    customMaterial = customMaterial,
                    color = rawColor.ifEmpty { null },
                    brand = brand,
                    labels = labels,
                    purchaseDate = purchaseDate,
                    purchasePrice = purchasePrice,
                    purchaseCurrency = null,
                    notes = notes,
                    archivedAt = archivedAt,
                    createdAt = createdAt,
                    updatedAt = updatedAt,
                )
        }

        return CsvParseResult.Valid(spools)
    }

    private fun List<String>.cell(index: Int): String = getOrNull(index).orEmpty()

    private fun normalizeHeader(raw: String): String =
        raw
            .trim()
            .lowercase(Locale.ROOT)
            .replace("_", "")
            .replace("-", "")
            .replace(" ", "")

    private fun findHeader(
        map: Map<String, Int>,
        vararg candidates: String,
    ): Int? {
        for (candidate in candidates) {
            map[candidate]?.let { return it }
        }
        return null
    }

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuotes) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    private fun formatNumber(value: Double): String = value.toBigDecimal().stripTrailingZeros().toPlainString()

    private fun parseDate(value: String): LocalDate? =
        try {
            LocalDate.parse(value)
        } catch (_: Exception) {
            try {
                OffsetDateTime.parse(value).toLocalDate()
            } catch (_: Exception) {
                null
            }
        }

    private fun parseInstant(value: String): Instant? =
        try {
            OffsetDateTime.parse(value).toInstant()
        } catch (_: Exception) {
            null
        }

    private fun parseRows(source: String): List<List<String>> {
        val rows = ArrayList<List<String>>()
        var currentRow = ArrayList<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < source.length) {
            val ch = source[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < source.length && source[i + 1] == '"') {
                        field.append('"')
                        i += 1
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                    }
                    '\r' -> {
                        if (i + 1 < source.length && source[i + 1] == '\n') i += 1
                        currentRow.add(field.toString())
                        field.setLength(0)
                        rows.add(currentRow)
                        currentRow = ArrayList()
                    }
                    '\n' -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                        rows.add(currentRow)
                        currentRow = ArrayList()
                    }
                    else -> field.append(ch)
                }
            }
            i += 1
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            rows.add(currentRow)
        }
        return rows
    }
}
