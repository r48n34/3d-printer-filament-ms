package com.spoolbook.app.ui

import com.spoolbook.app.data.InventorySnapshot
import com.spoolbook.app.domain.ActivityItem
import com.spoolbook.app.domain.Spool
import com.spoolbook.app.domain.SpoolLedger
import com.spoolbook.app.domain.activityNewestFirst
import com.spoolbook.app.domain.buildLedgers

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

    val spoolsById: Map<String, Spool> = snapshot.spools.associateBy { it.id }

    val spoolsByName: List<Spool> = snapshot.spools.sortedBy { it.name.lowercase() }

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
