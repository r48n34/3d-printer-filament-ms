package com.spoolbook.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.min

enum class SpoolStatusFilter { ACTIVE, ARCHIVED, ALL }

enum class StockStatus { ARCHIVED, BELOW_ZERO, RUNNING_LOW, IN_STOCK }

data class FilamentFilter(
    val search: String = "",
    val material: FilamentMaterial? = null,
    val label: String? = null,
    val status: SpoolStatusFilter = SpoolStatusFilter.ACTIVE,
)

data class InventorySummary(
    val activeCount: Int,
    val archivedCount: Int,
    val totalRemainingG: Double,
    val totalStartingG: Double,
    val stockPercent: Double,
)

fun summarizeInventory(
    spools: List<Spool>,
    ledgers: Map<String, SpoolLedger>,
): InventorySummary {
    val active = spools.filter { it.archivedAt == null }
    val remaining = active.sumOf { ledgers[it.id]?.balanceG ?: it.initialWeightG }
    val initial = active.sumOf { it.initialWeightG }
    val percent =
        if (active.isEmpty() || initial <= 0.0) {
            0.0
        } else {
            max(0.0, min(100.0, remaining / initial * 100.0))
        }
    return InventorySummary(
        activeCount = active.size,
        archivedCount = spools.size - active.size,
        totalRemainingG = roundTo(remaining, 2),
        totalStartingG = roundTo(initial, 2),
        stockPercent = percent,
    )
}

fun Spool.stockStatus(balanceG: Double): StockStatus =
    when {
        archivedAt != null -> StockStatus.ARCHIVED
        balanceG < 0.0 -> StockStatus.BELOW_ZERO
        progressPercent(initialWeightG, balanceG) < 20.0 -> StockStatus.RUNNING_LOW
        else -> StockStatus.IN_STOCK
    }

fun stockStatusLabel(status: StockStatus): String =
    when (status) {
        StockStatus.ARCHIVED -> "Archived spool"
        StockStatus.BELOW_ZERO -> "Below zero"
        StockStatus.RUNNING_LOW -> "Running low"
        StockStatus.IN_STOCK -> "In stock"
    }

fun filterSpools(
    spools: List<Spool>,
    filter: FilamentFilter,
): List<Spool> {
    val query = filter.search.trim()
    return spools
        .asSequence()
        .filter { spool ->
            when (filter.status) {
                SpoolStatusFilter.ACTIVE -> spool.archivedAt == null
                SpoolStatusFilter.ARCHIVED -> spool.archivedAt != null
                SpoolStatusFilter.ALL -> true
            }
        }.filter { filter.material == null || it.material == filter.material }
        .filter { spool ->
            val targetLabel = filter.label?.trim().orEmpty()
            targetLabel.isEmpty() || spool.labels.any { it.trim().equals(targetLabel, ignoreCase = true) }
        }.filter { spool ->
            query.isEmpty() ||
                spool.name.contains(query, ignoreCase = true) ||
                spool.brand.orEmpty().contains(query, ignoreCase = true) ||
                spool.labels.any { it.contains(query, ignoreCase = true) } ||
                effectiveMaterial(spool).contains(query, ignoreCase = true)
        }.sortedWith(
            compareByDescending<Spool> { it.createdAt }
                .thenByDescending { it.id },
        ).toList()
}

data class HistoryFilter(
    val search: String = "",
    val type: EntryType? = null,
    val spoolId: String? = null,
    val fromDate: LocalDate? = null,
    val toDate: LocalDate? = null,
)

fun filterHistory(
    activities: List<ActivityItem>,
    filter: HistoryFilter,
    zone: ZoneId = ZoneId.systemDefault(),
): List<ActivityItem> {
    val query = filter.search.trim()
    require(filter.fromDate == null || filter.toDate == null || !filter.fromDate.isAfter(filter.toDate)) {
        "The start date cannot be after the end date."
    }
    val from = filter.fromDate?.atStartOfDay(zone)?.toInstant()
    val toExclusive =
        filter.toDate
            ?.plusDays(1)
            ?.atStartOfDay(zone)
            ?.toInstant()
    return activities
        .asSequence()
        .filter { filter.type == null || it.type == filter.type }
        .filter { filter.spoolId == null || it.spoolId == filter.spoolId }
        .filter { entry ->
            query.isEmpty() ||
                when (entry.type) {
                    EntryType.PRINT -> entry.projectName.orEmpty().contains(query, ignoreCase = true)
                    EntryType.ADJUSTMENT -> entry.reason.orEmpty().contains(query, ignoreCase = true)
                }
        }.filter { from == null || !it.occurredAt.isBefore(from) }
        .filter { toExclusive == null || it.occurredAt.isBefore(toExclusive) }
        .sortedWith(activityNewestFirst)
        .toList()
}

fun archivedSpools(spools: List<Spool>): List<Spool> = spools.filter { it.archivedAt != null }

fun activeSpools(spools: List<Spool>): List<Spool> = spools.filter { it.archivedAt == null }

fun extractUniqueBrands(spools: List<Spool>): List<String> {
    val seen = LinkedHashMap<String, String>()
    for (spool in spools) {
        val trimmed = spool.brand?.trim().orEmpty()
        if (trimmed.isEmpty()) continue
        val key = trimmed.lowercase(java.util.Locale.ROOT)
        seen.putIfAbsent(key, trimmed)
    }
    return seen.values.sortedWith(String.CASE_INSENSITIVE_ORDER)
}

fun normalizeLabels(labels: Iterable<String>): List<String> {
    val seen = LinkedHashMap<String, String>()
    for (label in labels) {
        val trimmed = label.trim()
        if (trimmed.isEmpty()) continue
        val key = trimmed.lowercase(java.util.Locale.ROOT)
        seen.putIfAbsent(key, trimmed)
    }
    return seen.values.toList()
}

fun extractUniqueLabels(spools: List<Spool>): List<String> {
    val seen = LinkedHashMap<String, String>()
    for (spool in spools) {
        for (label in spool.labels) {
            val trimmed = label.trim()
            if (trimmed.isEmpty()) continue
            val key = trimmed.lowercase(java.util.Locale.ROOT)
            seen.putIfAbsent(key, trimmed)
        }
    }
    return seen.values.sortedWith(String.CASE_INSENSITIVE_ORDER)
}

fun timestampForFilename(
    instant: Instant,
    zone: ZoneId = ZoneId.systemDefault(),
): String = instant.atZone(zone).toLocalDate().toString()
