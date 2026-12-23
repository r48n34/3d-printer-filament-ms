package com.spoolbook.app.domain

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.max
import kotlin.math.min

/**
 * JavaScript's Math.round uses floor(x + 0.5), including for negative values.
 * java.lang.Math.round has the same tie-breaking rule, which keeps our ledger
 * totals aligned with the Spoolbook web app.
 */
fun roundTo(
    value: Double,
    places: Int,
): Double {
    if (!value.isFinite()) return value
    val factor =
        when (places) {
            2 -> 100.0
            4 -> 10_000.0
            else -> Math.pow(10.0, places.toDouble())
        }
    val scaled = value * factor
    if (scaled.isFinite() && kotlin.math.abs(scaled) < 9.0e18) {
        return Math.round(scaled).toDouble() / factor
    }
    // Math.round saturates its Long result. Use decimal rounding for large
    // finite amounts instead of turning them into a much smaller, false value.
    return BigDecimal.valueOf(value).setScale(places, RoundingMode.HALF_UP).toDouble()
}

fun printTotalG(
    quantity: Int,
    gramsPerItem: Double,
): Double = roundTo(quantity.toDouble() * gramsPerItem, 2)

fun printTotalG(print: PrintRecord): Double = printTotalG(print.quantity, print.gramsPerItem)

fun estimatedPrintCost(
    print: PrintRecord,
    spool: Spool,
): Double? = estimatedCost(spool.purchasePrice, spool.initialWeightG, printTotalG(print))

/**
 * The one costing formula used by ledgers and form previews. Unsupported or
 * non-finite inputs never produce a guessed cost.
 */
fun estimatedCost(
    purchasePrice: Double?,
    initialWeightG: Double,
    totalG: Double,
): Double? {
    val price = purchasePrice ?: return null
    if (!price.isFinite() || price < 0.0 || !initialWeightG.isFinite() || initialWeightG <= 0.0) return null
    if (!totalG.isFinite() || totalG < 0.0) return null
    return roundTo(price * totalG / initialWeightG, 4).takeIf { it.isFinite() && it >= 0.0 }
}

val activityChronologicalOrder: Comparator<ActivityItem> =
    compareBy<ActivityItem> { it.occurredAt }
        .thenBy { it.createdAt }
        .thenBy { it.id }

val activityNewestFirst: Comparator<ActivityItem> = activityChronologicalOrder.reversed()

fun buildActivities(
    prints: List<PrintRecord>,
    adjustments: List<AdjustmentRecord>,
): List<ActivityItem> = prints.map { it.toActivity() } + adjustments.map { it.toActivity() }

fun buildLedger(
    spool: Spool,
    prints: List<PrintRecord>,
    adjustments: List<AdjustmentRecord>,
): SpoolLedger {
    val activities =
        buildActivities(prints, adjustments)
            .filter { it.spoolId == spool.id }
            .sortedWith(activityChronologicalOrder)
    var running = spool.initialWeightG
    var printedTotal = 0.0
    var knownCostTotal = 0.0
    var costKnown = true
    var printCount = 0
    var adjustmentCount = 0
    val lines = ArrayList<LedgerLine>(activities.size)
    for (activity in activities) {
        when (activity.type) {
            EntryType.PRINT -> {
                val total = printTotalG(activity.quantity ?: 0, activity.gramsPerItem ?: 0.0)
                running -= total
                printedTotal += total
                printCount += 1
                val cost = estimatedCost(spool.purchasePrice, spool.initialWeightG, total)
                if (cost == null || !cost.isFinite()) costKnown = false else knownCostTotal += cost
                lines +=
                    LedgerLine(
                        activity = activity,
                        effectG = -total,
                        runningBalanceG = roundTo(running, 2),
                        printTotalG = total,
                        estimatedCost = cost,
                    )
            }
            EntryType.ADJUSTMENT -> {
                val amount = activity.amountG ?: 0.0
                val effect =
                    when (activity.adjustmentKind) {
                        AdjustmentKind.ADD -> amount
                        AdjustmentKind.REMOVE -> -amount
                        AdjustmentKind.SET -> amount - running
                        null -> 0.0
                    }
                running =
                    when (activity.adjustmentKind) {
                        AdjustmentKind.ADD -> running + amount
                        AdjustmentKind.REMOVE -> running - amount
                        AdjustmentKind.SET -> amount
                        null -> running
                    }
                adjustmentCount += 1
                lines +=
                    LedgerLine(
                        activity = activity,
                        effectG = effect,
                        runningBalanceG = roundTo(running, 2),
                    )
            }
        }
    }
    return SpoolLedger(
        spoolId = spool.id,
        entries = lines,
        balanceG = roundTo(running, 2),
        totalPrintedG = roundTo(printedTotal, 2),
        printCount = printCount,
        adjustmentCount = adjustmentCount,
        estimatedCost =
            if (costKnown && spool.purchasePrice?.isFinite() == true && spool.purchasePrice >= 0.0) {
                roundTo(knownCostTotal, 4).takeIf { it.isFinite() }
            } else {
                null
            },
    )
}

fun calculateBalance(
    spool: Spool,
    prints: List<PrintRecord>,
    adjustments: List<AdjustmentRecord>,
): Double = buildLedger(spool, prints, adjustments).balanceG

/**
 * Builds every spool ledger from one pass over history. Callers that need more
 * than one balance must use this instead of repeating a full scan per spool.
 */
fun buildLedgers(
    spools: List<Spool>,
    prints: List<PrintRecord>,
    adjustments: List<AdjustmentRecord>,
): Map<String, SpoolLedger> {
    val printsBySpool = prints.groupBy { it.spoolId }
    val adjustmentsBySpool = adjustments.groupBy { it.spoolId }
    return spools.associate { spool ->
        spool.id to
            buildLedger(
                spool = spool,
                prints = printsBySpool[spool.id].orEmpty(),
                adjustments = adjustmentsBySpool[spool.id].orEmpty(),
            )
    }
}

/**
 * Projects a ledger after an edit or insertion. Passing the original record's
 * ID excludes that record before the candidate is applied.
 */
fun projectBalance(
    spool: Spool,
    existingPrints: List<PrintRecord>,
    existingAdjustments: List<AdjustmentRecord>,
    replacedPrintId: String? = null,
    replacedAdjustmentId: String? = null,
    candidatePrint: PrintRecord? = null,
    candidateAdjustment: AdjustmentRecord? = null,
): Double {
    val prints =
        existingPrints.filterNot { it.id == replacedPrintId }.filter { it.spoolId == spool.id } +
            listOfNotNull(candidatePrint?.takeIf { it.spoolId == spool.id })
    val adjustments =
        existingAdjustments.filterNot { it.id == replacedAdjustmentId }.filter { it.spoolId == spool.id } +
            listOfNotNull(candidateAdjustment?.takeIf { it.spoolId == spool.id })
    return calculateBalance(spool, prints, adjustments)
}

fun effectiveMaterial(spool: Spool): String =
    when (spool.material) {
        FilamentMaterial.OTHER -> spool.customMaterial?.takeIf { it.isNotBlank() } ?: "Other"
        null -> "Unspecified"
        else -> spool.material.label
    }

fun progressPercent(
    initialWeightG: Double,
    balanceG: Double,
): Double = max(0.0, min(100.0, stockPercent(initialWeightG, balanceG)))

/** Unclamped share of the starting weight, used for stock labels and signs. */
fun stockPercent(
    initialWeightG: Double,
    balanceG: Double,
): Double {
    if (initialWeightG <= 0.0 || !initialWeightG.isFinite() || !balanceG.isFinite()) return 0.0
    return balanceG / initialWeightG * 100.0
}

/** Matches the web app's stock-percentage labels for near-zero and overfull spools. */
fun formatStockPercent(percent: Double): String {
    if (!percent.isFinite()) return "—"
    val rounded = roundTo(kotlin.math.abs(percent), 0)
    if (!rounded.isFinite()) return "—"
    if (rounded == 0.0) {
        return when {
            percent < 0.0 -> "−<1%"
            percent > 0.0 -> "<1%"
            else -> "0%"
        }
    }
    val magnitude = String.format(java.util.Locale.US, "%.0f", rounded)
    return if (percent < 0.0) "−$magnitude%" else "$magnitude%"
}

fun formatGramsCompact(value: Double): String {
    if (!value.isFinite()) return "—"
    val rounded = roundTo(value, 2).takeIf { it.isFinite() && kotlin.math.abs(it) < 1e15 } ?: return "—"
    val whole = rounded == Math.rint(rounded)
    return if (whole) {
        "%,.0f g".format(java.util.Locale.US, rounded)
    } else {
        "%,.2f g".format(java.util.Locale.US, rounded)
    }
}

fun formatMoney(
    value: Double,
    currency: String?,
): String {
    if (!value.isFinite()) return "—"
    val code = currency?.trim()?.uppercase()?.takeIf { it.isNotEmpty() } ?: "HKD"
    val amount = String.format(java.util.Locale.US, "%,.2f", roundTo(value, 2))
    return if (code.length == 3 && code.all { it.isLetter() }) {
        try {
            java.text.NumberFormat
                .getCurrencyInstance(
                    java.util.Locale
                        .Builder()
                        .setLanguage("en")
                        .setRegion("HK")
                        .build(),
                ).apply {
                    this.currency = java.util.Currency.getInstance(code)
                }.format(roundTo(value, 2))
        } catch (_: Exception) {
            "$code $amount"
        }
    } else {
        "$code $amount".trim()
    }
}

fun isValidHexColor(value: String?): Boolean = value != null && Regex("^#[0-9a-fA-F]{6}$").matches(value.trim())

fun parseHexColor(value: String?): Long? =
    if (isValidHexColor(value)) {
        value!!.trim().removePrefix("#").toLong(16) or 0xFF000000L
    } else {
        null
    }
