package com.spoolbook.app.ui.components

import com.spoolbook.app.domain.AdjustmentKind
import com.spoolbook.app.domain.formatGramsCompact
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private fun formatter(pattern: String): DateTimeFormatter = DateTimeFormatter.ofPattern(pattern, Locale.getDefault())

fun formatDateTime(
    instant: Instant,
    zone: ZoneId = ZoneId.systemDefault(),
): String = formatter("d MMM yyyy, HH:mm").format(instant.atZone(zone))

fun formatDate(
    instant: Instant,
    zone: ZoneId = ZoneId.systemDefault(),
): String = formatter("d MMM yyyy").format(instant.atZone(zone))

fun formatLocalDate(date: LocalDate): String = formatter("d MMM yyyy").format(date)

fun formatTime(
    hour: Int,
    minute: Int,
): String = String.format(Locale.US, "%02d:%02d", hour, minute)

fun formatSignedGrams(effectG: Double): String {
    val amount = formatGramsCompact(abs(effectG))
    return when {
        effectG > 0.0 -> "+$amount"
        effectG < 0.0 -> "−$amount"
        else -> amount
    }
}

fun formatPrintUsage(totalG: Double): String = "−${formatGramsCompact(totalG)}"

fun formatPrintDetail(
    quantity: Int,
    gramsPerItem: Double,
): String = "$quantity × ${formatGramsCompact(gramsPerItem)} per item"

fun countLabel(
    count: Int,
    singular: String,
): String = "$count ${if (count == 1) singular else "${singular}s"}"

fun adjustmentKindLabel(kind: AdjustmentKind?): String =
    when (kind) {
        AdjustmentKind.ADD -> "Added filament"
        AdjustmentKind.REMOVE -> "Removed filament"
        AdjustmentKind.SET -> "Balance recounted"
        null -> "Stock adjustment"
    }
