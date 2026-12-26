package com.spoolbook.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

enum class AnalyticsRange {
    DAYS_30,
    DAYS_90,
    YEAR_1,
    ALL,
}

data class MonthlyMetric(
    val yearMonth: YearMonth,
    val label: String,
    val usedG: Double,
    val cost: Double,
    val printCount: Int,
)

data class MaterialBreakdown(
    val material: String,
    val spoolCount: Int,
    val usedG: Double,
    val usageSharePercent: Double,
    val remainingG: Double,
    val totalSpend: Double,
    val estimatedPrintCost: Double,
    val avgPricePerKg: Double?,
)

data class BrandBreakdown(
    val brand: String,
    val spoolCount: Int,
    val usedG: Double,
    val usageSharePercent: Double,
    val totalSpend: Double,
    val estimatedPrintCost: Double,
)

data class TopSpoolMetric(
    val spool: Spool,
    val usedG: Double,
    val printCount: Int,
    val estimatedCost: Double?,
    val remainingG: Double,
    val stockPercent: Double,
)

data class TopProjectMetric(
    val projectName: String,
    val printCount: Int,
    val itemCount: Int,
    val usedG: Double,
    val estimatedCost: Double,
    val hasPricedPrints: Boolean,
)

data class InventoryAnalytics(
    val range: AnalyticsRange,
    val totalUsedG: Double,
    val printCount: Int,
    val totalItemsPrinted: Int,
    val avgGramsPerPrint: Double,
    val estimatedPrintCost: Double,
    val pricedPrintCount: Int,
    val unpricedPrintCount: Int,
    val totalInventorySpend: Double,
    val pricedSpoolCount: Int,
    val avgPricePerKg: Double?,
    val activeSpoolCount: Int,
    val archivedSpoolCount: Int,
    val lowStockCount: Int,
    val belowZeroCount: Int,
    val totalRemainingG: Double,
    val totalStartingG: Double,
    val utilizationPercent: Double,
    val monthly: List<MonthlyMetric>,
    val materials: List<MaterialBreakdown>,
    val brands: List<BrandBreakdown>,
    val topSpools: List<TopSpoolMetric>,
    val topProjects: List<TopProjectMetric>,
)

fun analyticsRangeStart(
    range: AnalyticsRange,
    now: Instant = Instant.now(),
    zone: ZoneId = ZoneId.systemDefault(),
): Instant? {
    val today = now.atZone(zone).toLocalDate()
    val startDate: LocalDate =
        when (range) {
            AnalyticsRange.DAYS_30 -> today.minusDays(30)
            AnalyticsRange.DAYS_90 -> today.minusDays(90)
            AnalyticsRange.YEAR_1 -> today.minusYears(1)
            AnalyticsRange.ALL -> return null
        }
    return startDate.atStartOfDay(zone).toInstant()
}

private class MonthlyAcc(
    var usedG: Double = 0.0,
    var cost: Double = 0.0,
    var printCount: Int = 0,
)

private class SpoolUsageAcc(
    var usedG: Double = 0.0,
    var printCount: Int = 0,
    var cost: Double = 0.0,
    var priced: Boolean = false,
)

private class ProjectAcc(
    val projectName: String,
    var printCount: Int = 0,
    var itemCount: Int = 0,
    var usedG: Double = 0.0,
    var cost: Double = 0.0,
    var hasPricedPrints: Boolean = false,
)

private class MaterialAcc(
    var spoolCount: Int = 0,
    var usedG: Double = 0.0,
    var remainingG: Double = 0.0,
    var totalSpend: Double = 0.0,
    var pricedWeightG: Double = 0.0,
    var estimatedPrintCost: Double = 0.0,
)

private class BrandAcc(
    val brand: String,
    var spoolCount: Int = 0,
    var usedG: Double = 0.0,
    var totalSpend: Double = 0.0,
    var estimatedPrintCost: Double = 0.0,
)

fun computeInventoryAnalytics(
    spools: List<Spool>,
    prints: List<PrintRecord>,
    ledgers: Map<String, SpoolLedger>,
    range: AnalyticsRange = AnalyticsRange.ALL,
    unbrandedLabel: String = "Unbranded",
    now: Instant = Instant.now(),
    zone: ZoneId = ZoneId.systemDefault(),
    locale: Locale = Locale.getDefault(),
): InventoryAnalytics {
    val start = analyticsRangeStart(range, now, zone)
    val startDate = start?.atZone(zone)?.toLocalDate()
    val spoolsById = spools.associateBy { it.id }

    val filteredPrints =
        if (start == null) {
            prints
        } else {
            prints.filter { !it.printedAt.isBefore(start) }
        }

    var totalUsedG = 0.0
    var totalItemsPrinted = 0
    var estimatedPrintCost = 0.0
    var pricedPrintCount = 0
    var unpricedPrintCount = 0

    val seenRunKeys = HashSet<String>()
    val seenMonthlyRunKeys = HashMap<YearMonth, MutableSet<String>>()
    val seenProjectRunKeys = HashMap<String, MutableSet<String>>()
    val monthlyAcc = LinkedHashMap<YearMonth, MonthlyAcc>()
    val spoolUsageAcc = LinkedHashMap<String, SpoolUsageAcc>()
    val projectAcc = LinkedHashMap<String, ProjectAcc>()

    for (print in filteredPrints) {
        val usedG = printTotalG(print)
        val spool = spoolsById[print.spoolId]
        val cost = spool?.let { estimatedPrintCost(print, it) }
        val runKey = print.amsPrintId?.takeIf { it.isNotBlank() } ?: print.id
        val isNewRun = seenRunKeys.add(runKey)

        totalUsedG += usedG
        if (isNewRun) {
            totalItemsPrinted += print.quantity
        }
        if (cost != null) {
            estimatedPrintCost += cost
            pricedPrintCount += 1
        } else {
            unpricedPrintCount += 1
        }

        val ym = YearMonth.from(print.printedAt.atZone(zone))
        val m = monthlyAcc.getOrPut(ym) { MonthlyAcc() }
        m.usedG += usedG
        m.cost += cost ?: 0.0
        if (seenMonthlyRunKeys.getOrPut(ym) { HashSet() }.add(runKey)) {
            m.printCount += 1
        }

        val s = spoolUsageAcc.getOrPut(print.spoolId) { SpoolUsageAcc() }
        s.usedG += usedG
        s.printCount += 1
        if (cost != null) {
            s.cost += cost
            s.priced = true
        }

        val trimmedProject = print.projectName.trim()
        val pKey = trimmedProject.lowercase(Locale.ROOT)
        val p = projectAcc.getOrPut(pKey) { ProjectAcc(trimmedProject) }
        if (seenProjectRunKeys.getOrPut(pKey) { HashSet() }.add(runKey)) {
            p.printCount += 1
            p.itemCount += print.quantity
        }
        p.usedG += usedG
        if (cost != null) {
            p.cost += cost
            p.hasPricedPrints = true
        }
    }

    val activeSpools = spools.filter { it.archivedAt == null }
    val archivedSpoolCount = spools.size - activeSpools.size

    var totalRemainingG = 0.0
    var totalStartingG = 0.0
    var lowStockCount = 0
    var belowZeroCount = 0

    for (spool in activeSpools) {
        val balance = ledgers[spool.id]?.balanceG ?: spool.initialWeightG
        totalRemainingG += balance
        totalStartingG += spool.initialWeightG
        when (spool.stockStatus(balance)) {
            StockStatus.BELOW_ZERO -> belowZeroCount += 1
            StockStatus.RUNNING_LOW -> lowStockCount += 1
            else -> Unit
        }
    }

    val spendSpools =
        if (start == null || startDate == null) {
            spools
        } else {
            spools.filter { spool ->
                val date = spool.purchaseDate
                if (date != null) {
                    !date.isBefore(startDate)
                } else {
                    !spool.createdAt.isBefore(start)
                }
            }
        }

    var totalInventorySpend = 0.0
    var pricedSpoolCount = 0
    var pricedWeightG = 0.0

    for (spool in spendSpools) {
        val price = spool.purchasePrice
        if (price != null && price.isFinite()) {
            totalInventorySpend += price
            pricedSpoolCount += 1
            pricedWeightG += spool.initialWeightG
        }
    }

    val avgPricePerKg =
        if (pricedWeightG > 0.0) {
            roundTo((totalInventorySpend / pricedWeightG) * 1000.0, 2)
        } else {
            null
        }

    val materialAcc = LinkedHashMap<String, MaterialAcc>()
    val brandAcc = LinkedHashMap<String, BrandAcc>()

    for (spool in spools) {
        val material = effectiveMaterial(spool)
        val usage = spoolUsageAcc[spool.id]
        val balance = if (spool.archivedAt != null) 0.0 else (ledgers[spool.id]?.balanceG ?: spool.initialWeightG)

        val m = materialAcc.getOrPut(material) { MaterialAcc() }
        m.spoolCount += 1
        m.usedG += usage?.usedG ?: 0.0
        m.remainingG += balance
        spool.purchasePrice?.takeIf { it.isFinite() }?.let { price ->
            m.totalSpend += price
            m.pricedWeightG += spool.initialWeightG
        }
        m.estimatedPrintCost += usage?.cost ?: 0.0

        val rawBrand =
            spool.brand
                ?.trim()
                .orEmpty()
                .ifEmpty { unbrandedLabel }
        val bKey = rawBrand.lowercase(Locale.ROOT)
        val b = brandAcc.getOrPut(bKey) { BrandAcc(rawBrand) }
        b.spoolCount += 1
        b.usedG += usage?.usedG ?: 0.0
        spool.purchasePrice?.takeIf { it.isFinite() }?.let { b.totalSpend += it }
        b.estimatedPrintCost += usage?.cost ?: 0.0
    }

    val safeTotalUsed = if (totalUsedG > 0.0) totalUsedG else 0.0

    val materials =
        materialAcc.entries
            .map { (material, data) ->
                MaterialBreakdown(
                    material = material,
                    spoolCount = data.spoolCount,
                    usedG = roundTo(data.usedG, 2),
                    usageSharePercent = if (safeTotalUsed > 0.0) roundTo(data.usedG / safeTotalUsed * 100.0, 2) else 0.0,
                    remainingG = roundTo(data.remainingG, 2),
                    totalSpend = roundTo(data.totalSpend, 2),
                    estimatedPrintCost = roundTo(data.estimatedPrintCost, 2),
                    avgPricePerKg =
                        if (data.pricedWeightG > 0.0) {
                            roundTo(data.totalSpend / data.pricedWeightG * 1000.0, 2)
                        } else {
                            null
                        },
                )
            }.sortedWith(
                compareByDescending<MaterialBreakdown> { it.usedG }
                    .thenByDescending { it.remainingG }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.material },
            )

    val brands =
        brandAcc.values
            .map { data ->
                BrandBreakdown(
                    brand = data.brand,
                    spoolCount = data.spoolCount,
                    usedG = roundTo(data.usedG, 2),
                    usageSharePercent = if (safeTotalUsed > 0.0) roundTo(data.usedG / safeTotalUsed * 100.0, 2) else 0.0,
                    totalSpend = roundTo(data.totalSpend, 2),
                    estimatedPrintCost = roundTo(data.estimatedPrintCost, 2),
                )
            }.sortedWith(
                compareByDescending<BrandBreakdown> { it.usedG }
                    .thenByDescending { it.totalSpend }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.brand },
            )

    val monthFormatter = DateTimeFormatter.ofPattern("MMM yy", locale)
    val monthly =
        monthlyAcc.entries
            .sortedBy { it.key }
            .takeLast(12)
            .map { (ym, data) ->
                MonthlyMetric(
                    yearMonth = ym,
                    label = ym.format(monthFormatter),
                    usedG = roundTo(data.usedG, 2),
                    cost = roundTo(data.cost, 2),
                    printCount = data.printCount,
                )
            }

    val topSpools =
        spoolUsageAcc.entries
            .mapNotNull { (spoolId, data) ->
                val spool = spoolsById[spoolId] ?: return@mapNotNull null
                val remaining = ledgers[spool.id]?.balanceG ?: spool.initialWeightG
                TopSpoolMetric(
                    spool = spool,
                    usedG = roundTo(data.usedG, 2),
                    printCount = data.printCount,
                    estimatedCost = if (data.priced) roundTo(data.cost, 2) else null,
                    remainingG = roundTo(remaining, 2),
                    stockPercent = stockPercent(spool.initialWeightG, remaining),
                )
            }.sortedWith(
                compareByDescending<TopSpoolMetric> { it.usedG }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.spool.name },
            ).take(5)

    val topProjects =
        projectAcc.values
            .map { data ->
                TopProjectMetric(
                    projectName = data.projectName,
                    printCount = data.printCount,
                    itemCount = data.itemCount,
                    usedG = roundTo(data.usedG, 2),
                    estimatedCost = roundTo(data.cost, 2),
                    hasPricedPrints = data.hasPricedPrints,
                )
            }.sortedWith(
                compareByDescending<TopProjectMetric> { it.usedG }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.projectName },
            ).take(5)

    val printCount = seenRunKeys.size
    val avgGramsPerPrint = if (printCount > 0) roundTo(totalUsedG / printCount, 2) else 0.0
    val utilizationPercent =
        if (totalStartingG > 0.0) {
            roundTo(max(0.0, min(100.0, (totalStartingG - totalRemainingG) / totalStartingG * 100.0)), 2)
        } else {
            0.0
        }

    return InventoryAnalytics(
        range = range,
        totalUsedG = roundTo(totalUsedG, 2),
        printCount = printCount,
        totalItemsPrinted = totalItemsPrinted,
        avgGramsPerPrint = avgGramsPerPrint,
        estimatedPrintCost = roundTo(estimatedPrintCost, 2),
        pricedPrintCount = pricedPrintCount,
        unpricedPrintCount = unpricedPrintCount,
        totalInventorySpend = roundTo(totalInventorySpend, 2),
        pricedSpoolCount = pricedSpoolCount,
        avgPricePerKg = avgPricePerKg,
        activeSpoolCount = activeSpools.size,
        archivedSpoolCount = archivedSpoolCount,
        lowStockCount = lowStockCount,
        belowZeroCount = belowZeroCount,
        totalRemainingG = roundTo(totalRemainingG, 2),
        totalStartingG = roundTo(totalStartingG, 2),
        utilizationPercent = utilizationPercent,
        monthly = monthly,
        materials = materials,
        brands = brands,
        topSpools = topSpools,
        topProjects = topProjects,
    )
}
