package com.spoolbook.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.spoolbook.app.MainActivity
import com.spoolbook.app.SpoolbookApp
import com.spoolbook.app.domain.SpoolLedger
import com.spoolbook.app.domain.WidgetSpool
import com.spoolbook.app.domain.WidgetSummary
import com.spoolbook.app.domain.buildLedger
import com.spoolbook.app.domain.buildWidgetSummary
import com.spoolbook.app.domain.formatGramsCompact
import com.spoolbook.app.domain.parseHexColor
import kotlin.math.roundToInt

class InventoryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = InventoryWidget()
}

class InventoryWidget : GlanceAppWidget() {
    /**
     * Five responsive sizes on the launcher grid:
     * - 180 x 90: compact strip focused on the most urgent active spool.
     * - 180 x 220: two columns wide, two rows tall — one-column ledger.
     * - 280 x 130: three columns wide, one row tall — compact ledger.
     * - 300 x 250: four columns wide, two rows tall — roomy ledger.
     * - 360 x 250: five columns wide, two rows tall — two-column board.
     */
    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            DpSize(180.dp, 90.dp),
            DpSize(180.dp, 220.dp),
            DpSize(280.dp, 130.dp),
            DpSize(300.dp, 250.dp),
            DpSize(360.dp, 250.dp),
        ),
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as SpoolbookApp
        val snapshot = app.container.repository.snapshot()
        val ledgers: Map<String, SpoolLedger> = snapshot.spools.associate { spool ->
            spool.id to buildLedger(spool, snapshot.prints, snapshot.adjustments)
        }
        val summary = buildWidgetSummary(snapshot.spools, ledgers)
        provideContent { WidgetContent(summary) }
    }
}

private val Ink = Color(0xFF17231C)
private val Lime = Color(0xFFD7FB4F)
private val Paper = Color(0xFFFBFCF8)
private val Sage = Color(0xFFC7D6C9)
private val Muted = Color(0xFF9FB6A4)
private val Warning = Color(0xFFFFC78A)
private val LedgerLine = Color(0xFF33483B)

private data class BoardSpec(
    val maxVisible: Int,
    val columns: Int,
    val horizontalPadding: Dp,
    val verticalPadding: Dp,
    val headerGap: Dp,
    val rowGap: Dp,
    val columnGap: Dp,
    val dense: Boolean,
    val narrow: Boolean,
)

@Composable
private fun WidgetContent(summary: WidgetSummary) {
    val size = LocalSize.current
    when (widgetLayoutFor(size.width.value, size.height.value)) {
        WidgetLayoutKind.COMPACT -> CompactWidget(summary)
        WidgetLayoutKind.NARROW_TALL -> SpoolBoard(summary, boardSpec(WidgetLayoutKind.NARROW_TALL))
        WidgetLayoutKind.WIDE -> SpoolBoard(summary, boardSpec(WidgetLayoutKind.WIDE))
        WidgetLayoutKind.LARGE -> SpoolBoard(summary, boardSpec(WidgetLayoutKind.LARGE))
        WidgetLayoutKind.WIDE_LARGE -> SpoolBoard(summary, boardSpec(WidgetLayoutKind.WIDE_LARGE))
    }
}

private fun boardSpec(kind: WidgetLayoutKind): BoardSpec = when (kind) {
    WidgetLayoutKind.NARROW_TALL -> BoardSpec(
        maxVisible = 3,
        columns = 1,
        horizontalPadding = 12.dp,
        verticalPadding = 14.dp,
        headerGap = 7.dp,
        rowGap = 6.dp,
        columnGap = 0.dp,
        dense = false,
        narrow = true,
    )
    WidgetLayoutKind.WIDE -> BoardSpec(
        maxVisible = 2,
        columns = 1,
        horizontalPadding = 12.dp,
        verticalPadding = 8.dp,
        headerGap = 4.dp,
        rowGap = 3.dp,
        columnGap = 0.dp,
        dense = true,
        narrow = false,
    )
    WidgetLayoutKind.LARGE -> BoardSpec(
        maxVisible = 4,
        columns = 1,
        horizontalPadding = 16.dp,
        verticalPadding = 14.dp,
        headerGap = 8.dp,
        rowGap = 5.dp,
        columnGap = 0.dp,
        dense = false,
        narrow = false,
    )
    WidgetLayoutKind.WIDE_LARGE -> BoardSpec(
        maxVisible = 8,
        columns = 2,
        horizontalPadding = 16.dp,
        verticalPadding = 14.dp,
        headerGap = 8.dp,
        rowGap = 5.dp,
        columnGap = 12.dp,
        dense = true,
        narrow = false,
    )
    WidgetLayoutKind.COMPACT -> BoardSpec(
        maxVisible = 1,
        columns = 1,
        horizontalPadding = 12.dp,
        verticalPadding = 11.dp,
        headerGap = 5.dp,
        rowGap = 0.dp,
        columnGap = 0.dp,
        dense = true,
        narrow = true,
    )
}

/**
 * The smallest strip stays fixed on a real spool: the most urgent active one
 * (low stock first, then lowest remaining weight), with direct links to open
 * that spool or log a print against it.
 */
@Composable
private fun CompactWidget(summary: WidgetSummary) {
    val context = LocalContext.current
    val openInventory = actionStartActivity(Intent(context, MainActivity::class.java))
    val first = summary.spools.firstOrNull()
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(Ink))
            .cornerRadius(24.dp)
            .padding(horizontal = 12.dp, vertical = 11.dp),
    ) {
        WidgetHeader(summary = summary, compact = true)
        Spacer(modifier = GlanceModifier.height(5.dp))
        if (first == null) {
            EmptyShelf(
                openInventory = openInventory,
                dense = true,
                modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
            )
        } else {
            SpoolRow(
                spool = first,
                detailAction = openSpoolAction(context, first.id),
                logAction = logSpoolAction(context, first.id),
                dense = true,
                showDivider = false,
                modifier = GlanceModifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SpoolBoard(summary: WidgetSummary, spec: BoardSpec) {
    val context = LocalContext.current
    val openInventory = actionStartActivity(Intent(context, MainActivity::class.java))
    val visible = summary.spools.take(spec.maxVisible)
    val extra = summary.spools.size - visible.size
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(Ink))
            .cornerRadius(24.dp)
            .padding(horizontal = spec.horizontalPadding, vertical = spec.verticalPadding),
    ) {
        // Glance forwards at most ten direct children to RemoteViews. Keep the
        // header gap inside the header row so a four-row ledger (header, four
        // rows, three gaps, flexible spacer, footer) stays within that limit.
        WidgetHeader(
            summary = summary,
            compact = false,
            dense = spec.dense,
            bottomPadding = spec.headerGap,
        )
        if (summary.spools.isEmpty()) {
            EmptyShelf(
                openInventory = openInventory,
                dense = false,
                modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
            )
            WidgetFooter(
                extraCount = 0,
                openInventory = openInventory,
                narrow = spec.narrow,
            )
        } else {
            if (spec.columns == 1) {
                visible.forEachIndexed { index, spool ->
                    if (index > 0) Spacer(modifier = GlanceModifier.height(spec.rowGap))
                    SpoolRow(
                        spool = spool,
                        detailAction = openSpoolAction(context, spool.id),
                        logAction = logSpoolAction(context, spool.id),
                        dense = spec.dense,
                        showDivider = index > 0,
                        modifier = GlanceModifier.fillMaxWidth(),
                    )
                }
            } else {
                val rowCount = (visible.size + spec.columns - 1) / spec.columns
                repeat(rowCount) { rowIndex ->
                    if (rowIndex > 0) Spacer(modifier = GlanceModifier.height(spec.rowGap))
                    Row(modifier = GlanceModifier.fillMaxWidth()) {
                        repeat(spec.columns) { columnIndex ->
                            if (columnIndex > 0) Spacer(modifier = GlanceModifier.width(spec.columnGap))
                            val spool = visible.getOrNull(rowIndex * spec.columns + columnIndex)
                            if (spool == null) {
                                Spacer(modifier = GlanceModifier.defaultWeight())
                            } else {
                                SpoolRow(
                                    spool = spool,
                                    detailAction = openSpoolAction(context, spool.id),
                                    logAction = logSpoolAction(context, spool.id),
                                    dense = spec.dense,
                                    showDivider = rowIndex > 0,
                                    modifier = GlanceModifier.defaultWeight(),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = GlanceModifier.defaultWeight())
            WidgetFooter(
                extraCount = extra,
                openInventory = openInventory,
                narrow = spec.narrow,
            )
        }
    }
}

@Composable
private fun WidgetHeader(
    summary: WidgetSummary,
    compact: Boolean,
    dense: Boolean = false,
    bottomPadding: Dp = 0.dp,
) {
    val first = summary.spools.firstOrNull()
    val statusText: String
    val statusColor: Color
    when {
        first == null -> {
            statusText = "No spools yet"
            statusColor = Muted
        }
        compact -> {
            statusText = if (first.lowStock) "Low stock" else "${summary.activeCount} active"
            statusColor = if (first.lowStock) Warning else Sage
        }
        summary.lowStockCount > 0 -> {
            statusText = "${summary.lowStockCount} low stock"
            statusColor = Warning
        }
        else -> {
            statusText = "${summary.activeCount} active"
            statusColor = Sage
        }
    }
    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(bottom = bottomPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Spoolbook",
            modifier = GlanceModifier.defaultWeight(),
            style = TextStyle(
                color = ColorProvider(Paper),
                fontSize = when {
                    compact -> 12.sp
                    dense -> 13.sp
                    else -> 15.sp
                },
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
        Text(
            text = statusText,
            style = TextStyle(
                color = ColorProvider(statusColor),
                fontSize = if (compact || dense) 10.sp else 11.sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun EmptyShelf(openInventory: Action, dense: Boolean, modifier: GlanceModifier) {
    Column(
        modifier = modifier
            .clickable(openInventory)
            .padding(horizontal = 2.dp, vertical = if (dense) 4.dp else 16.dp),
        verticalAlignment = if (dense) Alignment.Top else Alignment.CenterVertically,
    ) {
        Text(
            text = "Your shelf is empty",
            style = TextStyle(
                color = ColorProvider(Paper),
                fontSize = if (dense) 13.sp else 18.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
        Spacer(modifier = GlanceModifier.height(3.dp))
        Text(
            text = if (dense) "Tap to open inventory" else "Open Spoolbook and tap Add spool to start your shelf.",
            style = TextStyle(
                color = ColorProvider(Lime),
                fontSize = if (dense) 11.sp else 12.sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 2,
        )
    }
}

@Composable
private fun WidgetFooter(extraCount: Int, openInventory: Action, narrow: Boolean) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = when {
                extraCount > 0 && narrow -> "+$extraCount more"
                extraCount == 1 -> "+1 more spool"
                extraCount > 0 -> "+$extraCount more spools"
                narrow -> "Tap a spool"
                else -> "Tap a spool to open it"
            },
            modifier = GlanceModifier.defaultWeight(),
            style = TextStyle(color = ColorProvider(Muted), fontSize = 10.sp),
            maxLines = 1,
        )
        Text(
            text = if (narrow) "Shelf →" else "Open shelf →",
            modifier = GlanceModifier
                .clickable(openInventory)
                .padding(horizontal = 2.dp, vertical = 3.dp),
            style = TextStyle(
                color = ColorProvider(Lime),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
    }
}

/**
 * One real spool in the ledger. Its colored spine and two lines of type open
 * that spool's page. The separate lime "Log +" link opens the log-print form
 * with this spool already selected. Rows are flat and divided, never nested
 * cards inside the dark panel.
 */
@Composable
private fun SpoolRow(
    spool: WidgetSpool,
    detailAction: Action,
    logAction: Action,
    dense: Boolean,
    showDivider: Boolean,
    modifier: GlanceModifier = GlanceModifier,
) {
    val amountColor = if (spool.lowStock) Warning else Sage
    val infoPadding = if (dense) 4.dp else 6.dp
    val spineColor = parseHexColor(spool.colorHex)?.let { Color(it) } ?: Lime
    Column(modifier = modifier) {
        if (showDivider) {
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(ColorProvider(LedgerLine)),
            ) {}
        }
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(detailAction)
                    .padding(top = infoPadding, bottom = infoPadding, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = GlanceModifier
                        .width(4.dp)
                        .height(if (dense) 24.dp else 30.dp)
                        .cornerRadius(2.dp)
                        .background(ColorProvider(spineColor)),
                ) {}
                Spacer(modifier = GlanceModifier.width(9.dp))
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = spool.name,
                        style = TextStyle(
                            color = ColorProvider(Paper),
                            fontSize = if (dense) 12.sp else 13.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                    )
                    Text(
                        text = "${formatGramsCompact(spool.remainingG)} · ${spool.percent.roundToInt()}% left",
                        style = TextStyle(
                            color = ColorProvider(amountColor),
                            fontSize = 10.sp,
                        ),
                        maxLines = 1,
                    )
                }
            }
            Text(
                text = "Log +",
                modifier = GlanceModifier
                    .clickable(logAction)
                    .padding(
                        horizontal = if (dense) 5.dp else 6.dp,
                        vertical = if (dense) 7.dp else 8.dp,
                    ),
                style = TextStyle(
                    color = ColorProvider(Lime),
                    fontSize = if (dense) 11.sp else 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
        }
    }
}

private fun openSpoolAction(context: Context, spoolId: String): Action = actionStartActivity(
    Intent(context, MainActivity::class.java)
        .putExtra(WidgetIntents.EXTRA_WIDGET_ACTION, WidgetIntents.ACTION_OPEN_SPOOL)
        .putExtra(WidgetIntents.EXTRA_WIDGET_SPOOL_ID, spoolId),
)

private fun logSpoolAction(context: Context, spoolId: String): Action = actionStartActivity(
    Intent(context, MainActivity::class.java)
        .putExtra(WidgetIntents.EXTRA_WIDGET_ACTION, WidgetIntents.ACTION_LOG_PRINT)
        .putExtra(WidgetIntents.EXTRA_WIDGET_SPOOL_ID, spoolId),
)
