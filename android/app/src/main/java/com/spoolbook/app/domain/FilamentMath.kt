package com.spoolbook.app.domain

import kotlin.math.max
import kotlin.math.min

/**
 * JavaScript's Math.round uses floor(x + 0.5), including for negative values.
 * java.lang.Math.round has the same tie-breaking rule, which keeps our ledger
 * totals aligned with the Spoolbook web app.
 */
fun roundTo(value: Double, places: Int): Double {
    if (!value.isFinite()) return value
    val factor = when (places) {
        2 -> 100.0
        4 -> 10_000.0
        else -> Math.pow(10.0, places.toDouble())
    }
    return Math.round(value * factor).toDouble() / factor
}

fun printTotalG(quantity: Int, gramsPerItem: Double): Double =
    roundTo(quantity.toDouble() * gramsPerItem, 2)

fun printTotalG(print: PrintRecord): Double = printTotalG(print.quantity, print.gramsPerItem)

fun estimatedPrintCost(print: PrintRecord, spool: Spool): Double? {
    val price = spool.purchasePrice ?: return null
    if (!price.isFinite() || price < 0.0 || !spool.initialWeightG.isFinite() || spool.initialWeightG <= 0.0) return null
    return roundTo(price * printTotalG(print) / spool.initialWeightG, 4)
}

val activityChronologicalOrder: Comparator<ActivityItem> =
    compareBy<ActivityItem> { it.occurredAt }
        .thenBy { it.createdAt }
        .thenBy { it.id }

val activityNewestFirst: Comparator<ActivityItem> = activityChronologicalOrder.reversed()

fun buildActivities(prints: List<PrintRecord>, adjustments: List<AdjustmentRecord>): List<ActivityItem> =
    prints.map { it.toActivity() } + adjustments.map { it.toActivity() }

fun buildLedger(
    spool: Spool,
    prints: List<PrintRecord>,
    adjustments: List<AdjustmentRecord>,
): SpoolLedger {
    val activities = buildActivities(prints, adjustments)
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
                val price = spool.purchasePrice
                val cost = if (price == null || !price.isFinite() || price < 0.0 ||
                    !spool.initialWeightG.isFinite() || spool.initialWeightG <= 0.0
                ) null
                else roundTo(price * total / spool.initialWeightG, 4)
                if (cost == null) costKnown = false else knownCostTotal += cost
                lines += LedgerLine(
                    activity = activity,
                    effectG = -total,
                    runningBalanceG = roundTo(running, 2),
                    printTotalG = total,
                    estimatedCost = cost,
                )
            }
            EntryType.ADJUSTMENT -> {
                val amount = activity.amountG ?: 0.0
                val effect = when (activity.adjustmentKind) {
                    AdjustmentKind.ADD -> amount
                    AdjustmentKind.REMOVE -> -amount
                    AdjustmentKind.SET -> amount - running
                    null -> 0.0
                }
                running = when (activity.adjustmentKind) {
                    AdjustmentKind.ADD -> running + amount
                    AdjustmentKind.REMOVE -> running - amount
                    AdjustmentKind.SET -> amount
                    null -> running
                }
                adjustmentCount += 1
                lines += LedgerLine(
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
        estimatedCost = if (costKnown && spool.purchasePrice?.isFinite() == true && spool.purchasePrice >= 0.0) {
            roundTo(knownCostTotal, 4)
        } else null,
    )
}

fun calculateBalance(
    spool: Spool,
    prints: List<PrintRecord>,
    adjustments: List<AdjustmentRecord>,
): Double = buildLedger(spool, prints, adjustments).balanceG

/**
 * Projects a ledger after an edit or insertion. Passing the original record's
 * ID excludes that record before the candidate is applied.
 */
fun projectBalance(
    spool: Spool,
    existingPrints: List<PrintRecord>,
    existingAdjustments: List<AdjustmentRecord>,
    candidateId: String?,
    candidatePrint: PrintRecord? = null,
    candidateAdjustment: AdjustmentRecord? = null,
): Double {
    val prints = existingPrints.filterNot { it.id == candidateId }.filter { it.spoolId == spool.id } +
        listOfNotNull(candidatePrint?.takeIf { it.spoolId == spool.id })
    val adjustments = existingAdjustments.filterNot { it.id == candidateId }.filter { it.spoolId == spool.id } +
        listOfNotNull(candidateAdjustment?.takeIf { it.spoolId == spool.id })
    return calculateBalance(spool, prints, adjustments)
}

fun effectiveMaterial(spool: Spool): String = when (spool.material) {
    FilamentMaterial.OTHER -> spool.customMaterial?.takeIf { it.isNotBlank() } ?: "Other"
    null -> "Unspecified"
    else -> spool.material.label
}

fun progressPercent(initialWeightG: Double, balanceG: Double): Double {
    if (initialWeightG <= 0.0 || !initialWeightG.isFinite() || !balanceG.isFinite()) return 0.0
    return max(0.0, min(100.0, balanceG / initialWeightG * 100.0))
}

fun formatGramsCompact(value: Double): String {
    val rounded = roundTo(value, 2)
    val whole = rounded == Math.rint(rounded)
    return if (whole) "%,.0f g".format(java.util.Locale.US, rounded)
    else "%,.2f g".format(java.util.Locale.US, rounded)
}

fun formatMoney(value: Double, currency: String?): String {
    val code = currency?.trim()?.uppercase()?.takeIf { it.isNotEmpty() } ?: "HKD"
    val amount = String.format(java.util.Locale.US, "%,.2f", roundTo(value, 2))
    return if (code.length == 3 && code.all { it.isLetter() }) {
        try {
            java.text.NumberFormat.getCurrencyInstance(java.util.Locale.Builder().setLanguage("en").setRegion("HK").build()).apply {
                this.currency = java.util.Currency.getInstance(code)
            }.format(roundTo(value, 2))
        } catch (_: Exception) {
            "$code $amount"
        }
    } else {
        "$code $amount".trim()
    }
}

fun isValidHexColor(value: String?): Boolean =
    value != null && Regex("^#[0-9a-fA-F]{6}$").matches(value.trim())

fun parseHexColor(value: String?): Long? = if (isValidHexColor(value)) {
    value!!.trim().removePrefix("#").toLong(16) or 0xFF000000L
} else null
