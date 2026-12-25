package com.spoolbook.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.spoolbook.app.R
import com.spoolbook.app.domain.AdjustmentKind
import com.spoolbook.app.domain.StockStatus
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

@Composable
fun formatPrintDetail(
    quantity: Int,
    gramsPerItem: Double,
): String = stringResource(R.string.print_detail, quantity, formatGramsCompact(gramsPerItem))

fun countLabel(
    count: Int,
    singular: String,
): String = "$count ${if (count == 1) singular else "${singular}s"}"

@Composable
fun adjustmentKindLabel(
    kind: AdjustmentKind?,
    amountG: Double?,
): String =
    when (kind) {
        AdjustmentKind.ADD -> stringResource(R.string.added_filament)
        AdjustmentKind.REMOVE -> stringResource(R.string.removed_filament)
        AdjustmentKind.SET -> stringResource(R.string.balance_recounted, formatGramsCompact(amountG ?: 0.0))
        null -> stringResource(R.string.stock_adjustment)
    }

@Composable
fun amountLabel(kind: AdjustmentKind): String =
    when (kind) {
        AdjustmentKind.ADD -> stringResource(R.string.amount_to_add)
        AdjustmentKind.REMOVE -> stringResource(R.string.amount_removed)
        AdjustmentKind.SET -> stringResource(R.string.actual_remaining)
    }

@Composable
fun kindLabel(kind: AdjustmentKind): String =
    when (kind) {
        AdjustmentKind.ADD -> stringResource(R.string.add_filament)
        AdjustmentKind.REMOVE -> stringResource(R.string.remove_waste)
        AdjustmentKind.SET -> stringResource(R.string.set_weight)
    }

@Composable
fun stockStatusText(status: StockStatus): String =
    when (status) {
        StockStatus.ARCHIVED -> stringResource(R.string.status_archived_spool)
        StockStatus.BELOW_ZERO -> stringResource(R.string.status_below_zero)
        StockStatus.RUNNING_LOW -> stringResource(R.string.status_running_low)
        StockStatus.IN_STOCK -> stringResource(R.string.status_in_stock)
    }
