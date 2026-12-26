package com.spoolbook.app.domain

import com.spoolbook.app.data.InventorySnapshot

/**
 * Bounds that keep every supported input and every derived value representable
 * as a finite [Double]. They are intentionally far above real filament usage;
 * they are not display or pricing policy.
 */
object InventoryLimits {
    const val MIN_MEASURABLE_G = 0.001
    const val MAX_WEIGHT_G = 1_000_000.0
    const val MAX_AMOUNT_G = 1_000_000.0
    const val MAX_QUANTITY = 1_000_000
    const val MAX_PRICE = 1_000_000_000.0
}

class InventoryConflictException(
    message: String,
) : IllegalStateException(message)

fun Spool.validationError(): String? {
    if (id.isBlank()) return "A spool needs an ID."
    if (name.isBlank()) return "A spool needs a name."
    if (!initialWeightG.isFinite() ||
        initialWeightG < InventoryLimits.MIN_MEASURABLE_G ||
        initialWeightG > InventoryLimits.MAX_WEIGHT_G
    ) {
        return "Starting weight is outside the supported range."
    }
    val price = purchasePrice
    if (price != null && (!price.isFinite() || price < 0.0 || price > InventoryLimits.MAX_PRICE)) {
        return "Purchase price is outside the supported range."
    }
    return null
}

fun PrintRecord.validationError(): String? {
    if (id.isBlank()) return "A print needs an ID."
    if (spoolId.isBlank()) return "A print needs a spool."
    if (projectName.isBlank()) return "A print needs a project name."
    if (quantity !in 1..InventoryLimits.MAX_QUANTITY) return "Quantity is outside the supported range."
    if (!gramsPerItem.isFinite() ||
        gramsPerItem < InventoryLimits.MIN_MEASURABLE_G ||
        gramsPerItem > InventoryLimits.MAX_WEIGHT_G
    ) {
        return "Grams per item is outside the supported range."
    }
    val total = printTotalG(this)
    if (!total.isFinite() || total < 0.0) return "This print's total weight is outside the supported range."
    return null
}

fun AdjustmentRecord.validationError(): String? {
    if (id.isBlank()) return "An adjustment needs an ID."
    if (spoolId.isBlank()) return "An adjustment needs a spool."
    if (reason.isBlank()) return "An adjustment needs a reason."
    if (!amountG.isFinite() || amountG > InventoryLimits.MAX_AMOUNT_G) {
        return "Adjustment amount is outside the supported range."
    }
    if (kind == AdjustmentKind.SET) {
        if (amountG < 0.0) return "Actual weight cannot be negative."
    } else if (amountG < InventoryLimits.MIN_MEASURABLE_G) {
        return "Adjustment amount must be greater than zero."
    }
    return null
}

fun AmsGroup.validationError(): String? {
    if (id.isBlank()) return "An AMS group needs an ID."
    if (name.isBlank()) return "An AMS group needs a name."
    if (spoolIds.isEmpty()) return "Choose at least one spool for the AMS group."
    if (spoolIds.distinct().size != spoolIds.size) return "An AMS group cannot contain the same spool twice."
    return null
}

/** Returns the first invariant violation, if any. Valid data returns null. */
fun InventorySnapshot.validationError(): String? {
    val spoolsById = spools.associateBy { it.id }
    if (spoolsById.size != spools.size) return "The spool list contains duplicate IDs."
    if (prints.map { it.id }.toSet().size != prints.size) return "The print history contains duplicate IDs."
    if (adjustments.map { it.id }.toSet().size != adjustments.size) return "The adjustment list contains duplicate IDs."
    if (amsGroups.map { it.id }.toSet().size != amsGroups.size) return "The AMS group list contains duplicate IDs."
    spools.forEach { spool ->
        spool.validationError()?.let { return "Spool ${spool.name}: $it" }
    }
    prints.forEach { print ->
        print.validationError()?.let { return "Print ${print.projectName}: $it" }
        if (print.spoolId !in spoolsById) return "The print history contains a missing spool."
    }
    adjustments.forEach { adjustment ->
        adjustment.validationError()?.let { return "Adjustment ${adjustment.reason}: $it" }
        if (adjustment.spoolId !in spoolsById) return "An adjustment contains a missing spool."
    }
    amsGroups.forEach { group ->
        group.validationError()?.let { return "AMS group ${group.name}: $it" }
    }
    return null
}
