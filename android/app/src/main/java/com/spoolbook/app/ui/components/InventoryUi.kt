package com.spoolbook.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.spoolbook.app.domain.Spool
import com.spoolbook.app.domain.effectiveMaterial
import com.spoolbook.app.domain.formatGramsCompact
import com.spoolbook.app.domain.formatStockPercent
import com.spoolbook.app.domain.parseHexColor
import com.spoolbook.app.domain.progressPercent
import com.spoolbook.app.domain.stockPercent
import com.spoolbook.app.domain.stockStatus

fun Spool.subtitle(): String =
    listOfNotNull(
        brand?.takeIf { it.isNotBlank() },
        effectiveMaterial(this),
    ).joinToString(" · ")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpoolCard(
    spool: Spool,
    remainingG: Double,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val status = spool.stockStatus(remainingG)
    val fraction = (progressPercent(spool.initialWeightG, remainingG) / 100.0).toFloat()
    val colors = MaterialTheme.colorScheme
    val barColor = parseHexColor(spool.color)?.let(::Color) ?: colors.primary

    SurfaceCard(modifier = modifier, onClick = onClick) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SpoolColorSwatch(color = spool.color, size = 32.dp)
                Spacer(Modifier.width(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        spool.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        maxLines = 2,
                    )
                    if (spool.subtitle().isNotBlank()) {
                        Text(
                            spool.subtitle(),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
            if (spool.labels.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val visible = spool.labels.take(3)
                    val extra = spool.labels.size - visible.size
                    visible.forEach { label ->
                        SpoolLabelBadge(label = label)
                    }
                    if (extra > 0) {
                        SpoolLabelBadge(label = "+$extra")
                    }
                }
            }
            Spacer(Modifier.height(11.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            formatGramsCompact(remainingG),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (remainingG < 0.0) colors.error else colors.onSurface,
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            formatStockPercent(stockPercent(spool.initialWeightG, remainingG)),
                            modifier = Modifier.padding(bottom = 2.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(7.dp))
                    WeightProgress(
                        fraction = fraction,
                        modifier = Modifier.fillMaxWidth(0.82f),
                        color = barColor,
                        height = 5.dp,
                    )
                }
                Spacer(Modifier.width(12.dp))
                StatusChip(status)
            }
        }
    }
}

@Composable
private fun SpoolLabelBadge(label: String) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = colors.surfaceVariant,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
