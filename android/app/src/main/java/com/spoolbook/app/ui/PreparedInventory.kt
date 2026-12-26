package com.spoolbook.app.ui

import com.spoolbook.app.data.InventorySnapshot
import com.spoolbook.app.domain.ActivityItem
import com.spoolbook.app.domain.AmsGroup
import com.spoolbook.app.domain.PrintRecord
import com.spoolbook.app.domain.Spool
import com.spoolbook.app.domain.SpoolLedger
import com.spoolbook.app.domain.activityNewestFirst
import com.spoolbook.app.domain.buildLedgers
import com.spoolbook.app.domain.extractUniqueBrands
import com.spoolbook.app.domain.extractUniqueLabels

internal fun ActivityItem.activityKey(): String = "$type:$id"

/**
 * One immutable view of the inventory and its derived ledger data. It is built
 * on a background dispatcher from the same database snapshot, so every screen
 * observes consistent values without repeating full-history calculations.
 */
data class PreparedInventory(
    val snapshot: InventorySnapshot,
) {
    val spools: List<Spool> get() = snapshot.spools

    val prints get() = snapshot.prints

    val adjustments get() = snapshot.adjustments

    val amsGroups: List<AmsGroup> = snapshot.amsGroups.sortedBy { it.name.lowercase() }

    val amsGroupsById: Map<String, AmsGroup> = snapshot.amsGroups.associateBy { it.id }

    val amsPrintsById: Map<String, List<PrintRecord>> =
        snapshot.prints
            .filter { !it.amsPrintId.isNullOrBlank() }
            .groupBy { requireNotNull(it.amsPrintId) }

    val spoolsById: Map<String, Spool> = snapshot.spools.associateBy { it.id }

    val spoolsByName: List<Spool> = snapshot.spools.sortedBy { it.name.lowercase() }

    val uniqueBrands: List<String> = extractUniqueBrands(snapshot.spools)

    val uniqueLabels: List<String> = extractUniqueLabels(snapshot.spools)

    val ledgers: Map<String, SpoolLedger> = buildLedgers(snapshot.spools, snapshot.prints, snapshot.adjustments)

    val remainingBySpoolId: Map<String, Double> = ledgers.mapValues { it.value.balanceG }

    val activitiesNewestFirst: List<ActivityItem> =
        ledgers.values.flatMap { ledger -> ledger.entries.map { it.activity } }.sortedWith(activityNewestFirst)

    val activityEffects: Map<String, Double> =
        buildMap {
            for (ledger in ledgers.values) {
                for (line in ledger.entries) put(line.activity.activityKey(), line.effectG)
            }
        }
}
