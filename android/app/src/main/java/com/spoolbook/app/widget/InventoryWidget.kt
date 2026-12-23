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
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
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
import com.spoolbook.app.domain.parseHexColor
import kotlin.math.roundToInt

class InventoryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = InventoryWidget()
}

class InventoryWidget : GlanceAppWidget() {
    /**
     * Five responsive sizes on the launcher grid:
     * - 180 x 90: compact strip focused on the most urgent active spool.
     * - 180 x 220: narrow tall list showing up to three spools.
     * - 280 x 130: wide strip showing two spools.
     * - 300 x 250: default four-row list.
     * - 360 x 250: two-column board showing up to eight spools.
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
private val Sage = Color(0xFFC4D3C6)
private val Muted = Color(0xFF8FA394)
private val Warning = Color(0xFFFFC78A)
private val ActionTile = Color(0xFF233329)
private val SwatchRim = Color(0xFF56685C)

private data class BoardSpec(
    val maxVisible: Int,
    val columns: Int,
    val horizontalPadding: Dp,
    val verticalPadding: Dp,
    val headerGap: Dp,
    val rowGap: Dp,
    val columnGap: Dp,
    val dense: Boolean,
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
        horizontalPadding = 14.dp,
        verticalPadding = 14.dp,
        headerGap = 8.dp,
        rowGap = 10.dp,
        columnGap = 0.dp,
        dense = false,
    )
    WidgetLayoutKind.WIDE -> BoardSpec(
        maxVisible = 2,
        columns = 1,
        horizontalPadding = 14.dp,
        verticalPadding = 9.dp,
        headerGap = 4.dp,
        rowGap = 4.dp,
        columnGap = 0.dp,
        dense = true,
    )
    WidgetLayoutKind.LARGE -> BoardSpec(
        maxVisible = 4,
        columns = 1,
        horizontalPadding = 16.dp,
        verticalPadding = 14.dp,
        headerGap = 10.dp,
        rowGap = 8.dp,
        columnGap = 0.dp,
        dense = false,
    )
    WidgetLayoutKind.WIDE_LARGE -> BoardSpec(
        maxVisible = 8,
        columns = 2,
        horizontalPadding = 16.dp,
        verticalPadding = 14.dp,
        headerGap = 10.dp,
        rowGap = 8.dp,
        columnGap = 18.dp,
        dense = true,
    )
    WidgetLayoutKind.COMPACT -> BoardSpec(
        maxVisible = 1,
        columns = 1,
        horizontalPadding = 14.dp,
        verticalPadding = 12.dp,
        headerGap = 6.dp,
        rowGap = 0.dp,
        columnGap = 0.dp,
        dense = true,
    )
}

/**
 * The smallest strip focuses on the single most urgent active spool
 * (low stock first, then lowest remaining weight), vertically centered.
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
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        WidgetHeader(
            summary = summary,
            openInventory = openInventory,
            compact = true,
            dense = true,
        )
        Spacer(modifier = GlanceModifier.defaultWeight())
        if (first == null) {
            EmptyShelf(
                openInventory = openInventory,
                dense = true,
                modifier = GlanceModifier.fillMaxWidth(),
            )
        } else {
            SpoolRow(
                spool = first,
                detailAction = openSpoolAction(context, first.id),
                logAction = logSpoolAction(context, first.id),
                dense = true,
                modifier = GlanceModifier.fillMaxWidth(),
            )
        }
        Spacer(modifier = GlanceModifier.defaultWeight())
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
        // Header gap and row gaps are folded into padding so the Column stays
        // well under Glance's ten-child RemoteViews limit.
        WidgetHeader(
            summary = summary,
            openInventory = openInventory,
            compact = false,
            dense = spec.dense,
            bottomPadding = spec.headerGap,
        )
        if (summary.spools.isEmpty()) {
            EmptyShelf(
                openInventory = openInventory,
                dense = spec.dense,
                modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
            )
        } else {
            if (spec.columns == 1) {
                visible.forEachIndexed { index, spool ->
                    SpoolRow(
                        spool = spool,
                        detailAction = openSpoolAction(context, spool.id),
                        logAction = logSpoolAction(context, spool.id),
                        dense = spec.dense,
                        topPadding = if (index > 0) spec.rowGap else 0.dp,
                        modifier = GlanceModifier.fillMaxWidth(),
                    )
                }
            } else {
                val rowCount = (visible.size + spec.columns - 1) / spec.columns
                repeat(rowCount) { rowIndex ->
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .padding(top = if (rowIndex > 0) spec.rowGap else 0.dp),
                    ) {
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
                                    modifier = GlanceModifier.defaultWeight(),
                                )
                            }
                        }
                    }
                }
            }
            if (extra > 0) {
                Spacer(modifier = GlanceModifier.defaultWeight())
                MoreFooter(extraCount = extra, openInventory = openInventory)
            }
        }
    }
}

@Composable
private fun WidgetHeader(
    summary: WidgetSummary,
    openInventory: Action,
    compact: Boolean,
    dense: Boolean = false,
    bottomPadding: Dp = 0.dp,
) {
    val first = summary.spools.firstOrNull()
    val statusText: String
    val statusColor: Color
    when {
        first == null -> {
            statusText = ""
            statusColor = Muted
        }
        compact && first.lowStock -> {
            statusText = "Low"
            statusColor = Warning
        }
        summary.lowStockCount > 0 && !compact -> {
            statusText = "${summary.lowStockCount} low"
            statusColor = Warning
        }
        else -> {
            statusText = "${summary.activeCount} active"
            statusColor = Muted
        }
    }
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .clickable(openInventory)
            .padding(bottom = bottomPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Spoolbook",
            modifier = GlanceModifier.defaultWeight(),
            style = TextStyle(
                color = ColorProvider(Sage),
                fontSize = if (compact || dense) 11.sp else 12.sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
        )
        if (statusText.isNotEmpty()) {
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
}

@Composable
private fun EmptyShelf(openInventory: Action, dense: Boolean, modifier: GlanceModifier) {
    Column(
        modifier = modifier
            .clickable(openInventory)
            .padding(vertical = if (dense) 2.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "No active spools",
            style = TextStyle(
                color = ColorProvider(Paper),
                fontSize = if (dense) 12.sp else 15.sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
        )
        Spacer(modifier = GlanceModifier.height(2.dp))
        Text(
            text = "Tap to add one",
            style = TextStyle(
                color = ColorProvider(Lime),
                fontSize = if (dense) 10.sp else 12.sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun MoreFooter(extraCount: Int, openInventory: Action) {
    Text(
        text = "+$extraCount more",
        modifier = GlanceModifier
            .fillMaxWidth()
            .clickable(openInventory)
            .padding(top = 2.dp),
        style = TextStyle(
            color = ColorProvider(Muted),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
        ),
        maxLines = 1,
    )
}

/**
 * One active spool row: a color dot, name, rounded weight and percentage, and
 * a quiet tonal "+" tile to open the log-print form with that spool selected.
 * Rows are separated by whitespace alone — no divider lines or nested cards.
 */
@Composable
private fun SpoolRow(
    spool: WidgetSpool,
    detailAction: Action,
    logAction: Action,
    dense: Boolean,
    topPadding: Dp = 0.dp,
    modifier: GlanceModifier = GlanceModifier,
) {
    val metaColor = if (spool.lowStock) Warning else Muted
    val rowPadding = if (dense) 2.dp else 3.dp
    val parsedArgb = parseHexColor(spool.colorHex)
    val swatchColor = parsedArgb?.let { Color(it) } ?: Lime
    val showRim = parsedArgb != null && needsSwatchRim(parsedArgb)
    val buttonSize = if (dense) 26.dp else 28.dp
    val buttonRadius = if (dense) 8.dp else 9.dp

    Row(
        modifier = modifier.padding(top = topPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = GlanceModifier
                .defaultWeight()
                .clickable(detailAction)
                .padding(top = rowPadding, bottom = rowPadding, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SwatchDot(color = swatchColor, showRim = showRim)
            Spacer(modifier = GlanceModifier.width(if (dense) 8.dp else 10.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = spool.name,
                    style = TextStyle(
                        color = ColorProvider(Paper),
                        fontSize = if (dense) 12.sp else 13.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
                Text(
                    text = "${formatWidgetGrams(spool.remainingG)} · ${spool.percent.roundToInt()}%",
                    style = TextStyle(
                        color = ColorProvider(metaColor),
                        fontSize = if (dense) 10.sp else 11.sp,
                    ),
                    maxLines = 1,
                )
            }
        }
        Box(
            modifier = GlanceModifier
                .width(buttonSize)
                .height(buttonSize)
                .cornerRadius(buttonRadius)
                .background(ColorProvider(ActionTile))
                .clickable(logAction)
                .semantics { contentDescription = "Log print for ${spool.name}" },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "+",
                style = TextStyle(
                    color = ColorProvider(Lime),
                    fontSize = if (dense) 15.sp else 16.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
            )
        }
    }
}

/**
 * Renders a 10dp swatch dot slot so names align cleanly across rows. Dark
 * filament colors get a subtle outer rim so they stay visible on the ink surface.
 */
@Composable
private fun SwatchDot(color: Color, showRim: Boolean) {
    Box(
        modifier = GlanceModifier
            .width(10.dp)
            .height(10.dp)
            .cornerRadius(5.dp)
            .then(
                if (showRim) GlanceModifier.background(ColorProvider(SwatchRim))
                else GlanceModifier,
            ),
        contentAlignment = Alignment.Center,
    ) {
        val innerSize = if (showRim) 8.dp else 9.dp
        val innerRadius = if (showRim) 4.dp else 4.5.dp
        Box(
            modifier = GlanceModifier
                .width(innerSize)
                .height(innerSize)
                .cornerRadius(innerRadius)
                .background(ColorProvider(color)),
        ) {}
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
