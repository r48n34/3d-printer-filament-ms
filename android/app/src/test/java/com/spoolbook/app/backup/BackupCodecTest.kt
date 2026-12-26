package com.spoolbook.app.backup

import com.spoolbook.app.data.InventorySnapshot
import com.spoolbook.app.domain.AdjustmentKind
import com.spoolbook.app.domain.AdjustmentRecord
import com.spoolbook.app.domain.AmsGroup
import com.spoolbook.app.domain.FilamentMaterial
import com.spoolbook.app.domain.PrintRecord
import com.spoolbook.app.domain.Spool
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class BackupCodecTest {
    private val invalidBackupMessage = "This file isn't a valid Spoolbook backup."
    private val exportedAt = Instant.parse("2026-07-20T10:00:00Z")
    private val spool =
        Spool(
            id = "spool-1",
            name = "PETG Black",
            initialWeightG = 1000.0,
            material = FilamentMaterial.PETG,
            createdAt = Instant.parse("2026-07-20T10:00:00Z"),
            updatedAt = Instant.parse("2026-07-20T10:00:00Z"),
        )
    private val print =
        PrintRecord(
            id = "print-1",
            spoolId = spool.id,
            projectName = "Bracket",
            quantity = 2,
            gramsPerItem = 13.0,
            printedAt = Instant.parse("2026-07-20T11:00:00Z"),
            createdAt = Instant.parse("2026-07-20T11:00:00Z"),
            updatedAt = Instant.parse("2026-07-20T11:00:00Z"),
        )

    private val validWebBackup =
        """
        {
          "app": "spoolbook",
          "version": 1,
          "exportedAt": "2026-07-20T10:00:00.000Z",
          "spools": [{
            "id": "spool-1",
            "name": "PETG Black",
            "initialWeightG": 1000,
            "material": "PETG",
            "createdAt": "2026-07-20T10:00:00.000Z",
            "updatedAt": "2026-07-20T10:00:00.000Z"
          }],
          "prints": [{
            "id": "print-1",
            "spoolId": "spool-1",
            "projectName": "Bracket",
            "quantity": 2,
            "gramsPerItem": 13,
            "printedAt": "2026-07-20T11:00:00.000Z",
            "createdAt": "2026-07-20T11:00:00.000Z",
            "updatedAt": "2026-07-20T11:00:00.000Z"
          }],
          "adjustments": []
        }
        """.trimIndent()

    private fun validResult(source: String = validWebBackup): ValidatedBackup =
        (BackupCodec.parse(source) as BackupParseResult.Valid).backup

    private fun invalidMessage(source: String): String = (BackupCodec.parse(source) as BackupParseResult.Invalid).message

    @Test
    fun backupLimitCountsDecodedCharactersAcrossBufferBoundaries() {
        val text = "線材".repeat(9000)
        assertTrue(text.toByteArray().size > text.length)
        assertEquals(text, text.byteInputStream().bufferedReader().use { it.readBackupText(text.length) })
        assertEquals(null, text.reader().readBackupText(text.length - 1))
    }

    @Test
    fun oversizedExportFailsBeforeWritingAnUnrestorableBackup() {
        val snapshot = validResult().snapshot
        val spool = snapshot.spools.first().copy(notes = "x".repeat(MAX_BACKUP_CHARACTERS))
        val result = runCatching { BackupCodec.encode(InventorySnapshot(listOf(spool), emptyList(), emptyList()), exportedAt) }
        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun parsesVersionOneWebBackup() {
        val parsed = validResult()
        assertEquals(
            "PETG Black",
            parsed.snapshot.spools
                .single()
                .name,
        )
        assertEquals(
            FilamentMaterial.PETG,
            parsed.snapshot.spools
                .single()
                .material,
        )
        assertEquals(
            "Bracket",
            parsed.snapshot.prints
                .single()
                .projectName,
        )
        assertEquals(
            2,
            parsed.snapshot.prints
                .single()
                .quantity,
        )
        assertEquals(Instant.parse("2026-07-20T10:00:00Z"), parsed.exportedAt)
        val preview = parsed.preview()
        assertEquals(1, preview.spoolCount)
        assertEquals(1, preview.activeSpoolCount)
        assertEquals(0, preview.archivedSpoolCount)
        assertEquals(1, preview.printCount)
        assertEquals(0, preview.adjustmentCount)
    }

    @Test
    fun acceptsWebPurchaseDatesSerializedAsIsoTimestamps() {
        val withUtcTimestamp =
            validWebBackup.replace(
                "\"material\": \"PETG\",",
                "\"material\": \"PETG\", \"purchaseDate\": \"2026-10-02T00:00:00.000Z\",",
            )
        assertEquals(
            LocalDate.of(2026, 10, 2),
            validResult(withUtcTimestamp)
                .snapshot.spools
                .single()
                .purchaseDate,
        )
        val withOffsetTimestamp =
            withUtcTimestamp.replace(
                "2026-10-02T00:00:00.000Z",
                "2026-10-02T23:30:00+08:00",
            )
        assertEquals(
            LocalDate.of(2026, 10, 2),
            validResult(withOffsetTimestamp)
                .snapshot.spools
                .single()
                .purchaseDate,
        )
        val withInvalidDate =
            withUtcTimestamp.replace(
                "2026-10-02T00:00:00.000Z",
                "2026-13-40T00:00:00Z",
            )
        assertEquals(invalidBackupMessage, invalidMessage(withInvalidDate))
    }

    @Test
    fun rejectsMalformedJsonAndOrphanedHistory() {
        assertTrue(invalidMessage("{").contains("not valid JSON"))
        val orphan = validWebBackup.replace("\"spoolId\": \"spool-1\"", "\"spoolId\": \"missing-spool\"")
        assertTrue(invalidMessage(orphan).contains("missing spool"))
    }

    @Test
    fun rejectsDuplicateIdsRequiredFieldsAndWrongSchemaVersion() {
        val secondPrint =
            validWebBackup
                .substringAfter("\"prints\": [")
                .substringBefore("],")
                .trim()
                .removeSuffix(",")
        val withDuplicate =
            validWebBackup.replace(
                "\"prints\": [$secondPrint]",
                "\"prints\": [$secondPrint, $secondPrint]",
            )
        assertEquals("The print history contains duplicate IDs.", invalidMessage(withDuplicate))
        val missingName = validWebBackup.replace("\"name\": \"PETG Black\",", "\"name\": \"\",")
        assertEquals(invalidBackupMessage, invalidMessage(missingName))
        assertTrue(invalidMessage(validWebBackup.replace("\"version\": 1", "\"version\": 2")).contains("version isn't supported"))
        assertTrue(
            invalidMessage(validWebBackup.replace("\"app\": \"spoolbook\"", "\"app\": \"other\"")).contains("isn't a Spoolbook backup"),
        )
        assertEquals(invalidBackupMessage, invalidMessage(validWebBackup.replace("\"initialWeightG\": 1000", "\"initialWeightG\": -2")))
        assertEquals(invalidBackupMessage, invalidMessage(validWebBackup.replace("\"quantity\": 2", "\"quantity\": 0")))
    }

    @Test
    fun explicitNullsAndInvalidDatesAreRejectedNotSilentlyDropped() {
        val nullBrand = validWebBackup.replace("\"material\": \"PETG\",", "\"material\": \"PETG\", \"brand\": null,")
        assertEquals(invalidBackupMessage, invalidMessage(nullBrand))
        val badDate = validWebBackup.replace("\"createdAt\": \"2026-07-20T10:00:00.000Z\"", "\"createdAt\": \"yesterday\"")
        assertEquals(invalidBackupMessage, invalidMessage(badDate))
        val badMaterial = validWebBackup.replace("\"material\": \"PETG\"", "\"material\": \"Wood\"")
        assertEquals(invalidBackupMessage, invalidMessage(badMaterial))
        assertFalse(BackupCodec.parse("[]") is BackupParseResult.Valid)
        assertTrue(invalidMessage("[]").contains("isn't a Spoolbook backup"))
    }

    @Test
    fun validationErrorsAreNotSharedBetweenConsecutiveParses() {
        // A missing field used to be reported through shared mutable state. Interleave
        // failing backups with valid ones and verify each failure keeps its own message.
        val missingSpoolName = validWebBackup.replace("\"name\": \"PETG Black\",", "")
        val missingProjectName = validWebBackup.replace("\"projectName\": \"Bracket\",", "")
        val missingExportTime = validWebBackup.replace("\"exportedAt\": \"2026-07-20T10:00:00.000Z\",", "")
        assertEquals(invalidBackupMessage, invalidMessage(missingSpoolName))
        assertEquals(invalidBackupMessage, invalidMessage(missingProjectName))
        assertEquals(invalidBackupMessage, invalidMessage(missingExportTime))
        assertTrue(validResult().snapshot.spools.isNotEmpty())
        assertEquals(invalidBackupMessage, invalidMessage(missingSpoolName))
        assertEquals(invalidBackupMessage, invalidMessage(missingProjectName))
    }

    @Test
    fun roundTripsAllFieldsIncludingCustomMaterialAdjustmentsAndArchivedSpool() {
        val fullSpool =
            spool.copy(
                material = FilamentMaterial.OTHER,
                customMaterial = "Carbon fibre nylon",
                color = "#FF8800",
                brand = "Polymaker",
                labels = listOf("Drybox", "Matte"),
                purchaseDate = LocalDate.of(2026, 1, 2),
                purchasePrice = 199.95,
                purchaseCurrency = null,
                notes = "Keep sealed",
                archivedAt = Instant.parse("2026-07-21T00:00:00Z"),
                updatedAt = Instant.parse("2026-07-21T00:00:00Z"),
            )
        val fullPrint = print.copy(notes = "Two per plate", amsPrintId = "ams-batch-1")
        val adjustment =
            AdjustmentRecord(
                id = "adjustment-1",
                spoolId = spool.id,
                kind = AdjustmentKind.REMOVE,
                amountG = 12.5,
                reason = "Purge tower",
                adjustedAt = Instant.parse("2026-07-20T12:00:00Z"),
                notes = "Failed retraction",
                createdAt = Instant.parse("2026-07-20T12:00:00Z"),
                updatedAt = Instant.parse("2026-07-20T12:00:00Z"),
            )
        val group =
            AmsGroup(
                id = "ams-group-1",
                name = "AMS 1",
                spoolIds = listOf(spool.id),
                notes = "Primary unit",
                createdAt = Instant.parse("2026-07-20T10:00:00Z"),
                updatedAt = Instant.parse("2026-07-20T10:00:00Z"),
            )
        val snapshot = InventorySnapshot(listOf(fullSpool), listOf(fullPrint), listOf(adjustment), listOf(group))
        val encoded = BackupCodec.encode(snapshot, exportedAt)
        val root = Json.parseToJsonElement(encoded) as JsonObject
        assertEquals("spoolbook", (root["app"] as JsonPrimitive).content)
        assertEquals("1", (root["version"] as JsonPrimitive).content)
        assertTrue(root.containsKey("spools"))
        assertFalse((root["spools"] as kotlinx.serialization.json.JsonArray)[0].jsonObject.containsKey("nullField"))
        assertFalse(root.toString().contains(":\"null\"") || encoded.contains(": null"))
        assertFalse(encoded.contains("purchaseCurrency"))
        val decoded = validResult(encoded)
        assertEquals(snapshot, decoded.snapshot)
        assertEquals(exportedAt, decoded.exportedAt)
        val preview = decoded.preview()
        assertEquals(1, preview.archivedSpoolCount)
        assertEquals(0, preview.activeSpoolCount)
        assertEquals(1, preview.adjustmentCount)
    }

    @Test
    fun parsesExpandedMaterialsAndLegacyPurchaseCurrency() {
        val withNewMaterialAndLegacyCurrency =
            validWebBackup.replace(
                "\"material\": \"PETG\",",
                "\"material\": \"PLA-CF\", \"purchasePrice\": 180, \"purchaseCurrency\": \"HKD\",",
            )
        val parsed = validResult(withNewMaterialAndLegacyCurrency)
        val parsedSpool = parsed.snapshot.spools.single()
        assertEquals(FilamentMaterial.PLA_CF, parsedSpool.material)
        assertEquals(180.0, parsedSpool.purchasePrice!!, 0.0)
        val reEncoded = BackupCodec.encode(parsed.snapshot, exportedAt)
        assertFalse(reEncoded.contains("purchaseCurrency"))
    }

    private val kotlinx.serialization.json.JsonElement.jsonObject: JsonObject
        get() = this as JsonObject

    @Test
    fun importFromWebWithAdjustmentsAndArchivedSpoolMatchesWebV1Contract() {
        val source =
            buildJsonObject {
                put("app", "spoolbook")
                put("version", 1)
                put("exportedAt", "2026-07-20T10:00:00.000Z")
                put(
                    "spools",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put("id", "s1")
                                put("name", "Old PLA")
                                put("initialWeightG", 800)
                                put("material", "PLA")
                                put("archivedAt", "2026-07-21T00:00:00.000Z")
                                put("createdAt", "2026-07-20T10:00:00.000Z")
                                put("updatedAt", "2026-07-21T00:00:00.000Z")
                            },
                        )
                    },
                )
                put("prints", buildJsonArray { })
                put(
                    "adjustments",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put("id", "a1")
                                put("spoolId", "s1")
                                put("kind", "add")
                                put("amountG", 25)
                                put("reason", "Refill")
                                put("adjustedAt", "2026-07-20T12:00:00Z")
                                put("createdAt", "2026-07-20T12:00:00Z")
                                put("updatedAt", "2026-07-20T12:00:00Z")
                            },
                        )
                    },
                )
            }.toString()
        val parsed = validResult(source)
        assertEquals(
            AdjustmentKind.ADD,
            parsed.snapshot.adjustments
                .single()
                .kind,
        )
        assertEquals(
            25.0,
            parsed.snapshot.adjustments
                .single()
                .amountG,
            0.0,
        )
        assertEquals(1, parsed.preview().archivedSpoolCount)
        assertEquals("This backup is too large to import.", invalidMessage(" ".repeat(MAX_BACKUP_CHARACTERS + 1)))
    }

    @Test
    fun rejectsZeroQuantityAdjustmentsAndUnsupportedBounds() {
        val zeroAdjustment =
            validWebBackup.replace(
                "\"adjustments\": []",
                "\"adjustments\": [{\"id\":\"a1\",\"spoolId\":\"spool-1\",\"kind\":\"remove\",\"amountG\":0,\"reason\":\"Purge\",\"adjustedAt\":\"2026-07-20T11:00:00.000Z\",\"createdAt\":\"2026-07-20T11:00:00.000Z\",\"updatedAt\":\"2026-07-20T11:00:00.000Z\"}]",
            )
        assertEquals(invalidBackupMessage, invalidMessage(zeroAdjustment))
        assertEquals(
            invalidBackupMessage,
            invalidMessage(validWebBackup.replace("\"initialWeightG\": 1000", "\"initialWeightG\": 1000000001")),
        )
        assertEquals(invalidBackupMessage, invalidMessage(validWebBackup.replace("\"quantity\": 2", "\"quantity\": 1000001")))
        assertTrue(
            runCatching {
                BackupCodec.encode(
                    InventorySnapshot(listOf(spool.copy(initialWeightG = Double.POSITIVE_INFINITY)), emptyList(), emptyList()),
                    exportedAt,
                )
            }.exceptionOrNull() is IllegalArgumentException,
        )
    }
}
