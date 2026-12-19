package com.spoolbook.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spoolbook.app.data.InventorySnapshot
import com.spoolbook.app.domain.Spool
import com.spoolbook.app.domain.SpoolLedger
import com.spoolbook.app.domain.buildLedger
import com.spoolbook.app.domain.effectiveMaterial
import com.spoolbook.app.domain.formatGramsCompact
import com.spoolbook.app.domain.formatMoney
import com.spoolbook.app.domain.progressPercent
import com.spoolbook.app.domain.stockStatus
import com.spoolbook.app.domain.StockStatus

fun InventorySnapshot.ledgersBySpool(): Map<String, SpoolLedger> =
    spools.associate { spool ->
        spool.id to buildLedger(
            spool = spool,
            prints = prints.filter { it.spoolId == spool.id },
            adjustments = adjustments.filter { it.spoolId == spool.id },
        )
    }

fun InventorySnapshot.spoolsById(): Map<String, Spool> = spools.associateBy { it.id }

fun Spool.subtitle(): String = listOfNotNull(
    brand?.takeIf { it.isNotBlank() },
    effectiveMaterial(this),
    colorNameForDisplay(),
).joinToString(" · ")

private fun Spool.colorNameForDisplay(): String? =
    color?.takeIf { it.isNotBlank() }?.let { if (it.startsWith("#")) it.uppercase() else it }

@Composable
fun SpoolCard(
    spool: Spool,
    remainingG: Double,
    totalPrintedG: Double,
    estimatedCost: Double?,
    printCount: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val status = spool.stockStatus(remainingG)
    val fraction = (progressPercent(spool.initialWeightG, remainingG) / 100.0).toFloat()
    SurfaceCard(modifier = modifier, onClick = onClick) {
        Column(modifier = Modifier.padding(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SpoolColorSwatch(color = spool.color, size = 68.dp, corner = 20.dp)
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            spool.name,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 23.sp,
                        )
                        Spacer(Modifier.width(8.dp))
                        StatusChip(status)
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        spool.subtitle(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    formatGramsCompact(remainingG),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (remainingG < 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    "remaining of ${formatGramsCompact(spool.initialWeightG)}",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${progressPercent(spool.initialWeightG, remainingG).toInt().coerceIn(0, 100)}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))
            WeightProgress(
                fraction = fraction,
                color = when (status) {
                    StockStatus.BELOW_ZERO -> MaterialTheme.colorScheme.error
                    StockStatus.RUNNING_LOW -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.primary
                },
            )
            Spacer(Modifier.height(11.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Used ${formatGramsCompact(totalPrintedG)} · $printCount ${if (printCount == 1) "print" else "prints"}",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    estimatedCost?.let { "Est. ${formatMoney(it, spool.purchaseCurrency)}" } ?: "Cost not tracked",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}
