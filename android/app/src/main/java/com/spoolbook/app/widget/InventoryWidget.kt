package com.spoolbook.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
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
import com.spoolbook.app.R
import com.spoolbook.app.SpoolbookApp
import com.spoolbook.app.domain.SpoolLedger
import com.spoolbook.app.domain.WidgetSpool
import com.spoolbook.app.domain.WidgetSummary
import com.spoolbook.app.domain.buildLedgers
import com.spoolbook.app.domain.buildWidgetSummary
import com.spoolbook.app.domain.formatStockPercent
import com.spoolbook.app.domain.parseHexColor
import java.util.Locale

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
    override val sizeMode: SizeMode =
        SizeMode.Responsive(
            setOf(
                DpSize(180.dp, 90.dp),
                DpSize(180.dp, 220.dp),
                DpSize(280.dp, 130.dp),
                DpSize(300.dp, 250.dp),
                DpSize(360.dp, 250.dp),
            ),
        )

    override suspend fun provideGlance(
        context: Context,
        id: GlanceId,
    ) {
        val app = context.applicationContext as SpoolbookApp
        val snapshot = app.container.repository.snapshot()
        val ledgers: Map<String, SpoolLedger> = buildLedgers(snapshot.spools, snapshot.prints, snapshot.adjustments)
        val summary = buildWidgetSummary(snapshot.spools, ledgers)
        provideContent {
            // Collect inside the Glance composition so an explicit in-app theme
            // or system change recolours the live widget session without a restart.
            val themeMode by app.container.themePreferences.theme
                .collectAsState()
            val systemDark by app.systemDark.collectAsState()
            val languageMode by app.container.languagePreferences.language
                .collectAsState()
            val systemLanguage by app.systemLanguage.collectAsState()
            val palette = widgetPalette(themeMode.resolve(systemDark))
            val language = if (languageMode == com.spoolbook.app.settings.AppLanguage.SYSTEM) systemLanguage else languageMode
            val localizedContext =
                remember(language) {
                    val configuration = android.content.res.Configuration(context.resources.configuration)
                    configuration.setLocale(Locale.forLanguageTag(language.languageTag ?: "en"))
                    context.createConfigurationContext(configuration)
                }
            // Glance has its own context. Keep plural resources on the same widget locale.
            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalResources provides localizedContext.resources,
            ) {
                WidgetContent(summary, palette)
            }
        }
    }
}

/**
 * Glacier glass: a translucent frost with cool refraction and a bright inner
 * rim. The drawable owns the contour, so the matching radius only clips content
 * and keeps launchers with outline-based widget masks consistent.
 */
private fun GlanceModifier.glacierGlass(
    compact: Boolean,
    palette: WidgetPalette,
): GlanceModifier =
    background(
        ImageProvider(if (compact) palette.compactSurface else palette.boardSurface),
    ).cornerRadius(if (compact) 18.dp else 20.dp)

private fun GlanceModifier.cobaltGlass(palette: WidgetPalette): GlanceModifier =
    background(ImageProvider(palette.actionSurface))
        .cornerRadius(9.dp)

private data class BoardSpec(
    val maxVisible: Int,
    val columns: Int,
    val horizontalPadding: Dp,
    val verticalPadding: Dp,
    val headerGap: Dp,
    val rowGap: Dp,
    val columnGap: Dp,
    val rowHeight: Dp,
    val buttonSize: Dp,
    val touchWidth: Dp,
    val dense: Boolean,
)

@Composable
private fun WidgetContent(
    summary: WidgetSummary,
    palette: WidgetPalette,
) {
    val size = LocalSize.current
    when (widgetLayoutFor(size.width.value, size.height.value)) {
        WidgetLayoutKind.COMPACT -> CompactWidget(summary, palette)
        WidgetLayoutKind.NARROW_TALL -> SpoolBoard(summary, boardSpec(WidgetLayoutKind.NARROW_TALL), palette)
        WidgetLayoutKind.WIDE -> SpoolBoard(summary, boardSpec(WidgetLayoutKind.WIDE), palette)
        WidgetLayoutKind.LARGE -> SpoolBoard(summary, boardSpec(WidgetLayoutKind.LARGE), palette)
        WidgetLayoutKind.WIDE_LARGE -> SpoolBoard(summary, boardSpec(WidgetLayoutKind.WIDE_LARGE), palette)
    }
}

private fun boardSpec(kind: WidgetLayoutKind): BoardSpec =
    when (kind) {
        WidgetLayoutKind.NARROW_TALL ->
            BoardSpec(
                maxVisible = 3,
                columns = 1,
                horizontalPadding = 14.dp,
                verticalPadding = 12.dp,
                headerGap = 8.dp,
                rowGap = 6.dp,
                columnGap = 0.dp,
                rowHeight = 42.dp,
                buttonSize = 30.dp,
                touchWidth = 40.dp,
                dense = false,
            )
        WidgetLayoutKind.WIDE ->
            BoardSpec(
                maxVisible = 2,
                columns = 1,
                horizontalPadding = 16.dp,
                verticalPadding = 12.dp,
                headerGap = 3.dp,
                rowGap = 2.dp,
                columnGap = 0.dp,
                rowHeight = 34.dp,
                buttonSize = 28.dp,
                touchWidth = 40.dp,
                dense = true,
            )
        WidgetLayoutKind.LARGE ->
            BoardSpec(
                maxVisible = 4,
                columns = 1,
                horizontalPadding = 16.dp,
                verticalPadding = 14.dp,
                headerGap = 6.dp,
                rowGap = 4.dp,
                columnGap = 0.dp,
                rowHeight = 40.dp,
                buttonSize = 32.dp,
                touchWidth = 44.dp,
                dense = false,
            )
        WidgetLayoutKind.WIDE_LARGE ->
            BoardSpec(
                maxVisible = 8,
                columns = 2,
                horizontalPadding = 16.dp,
                verticalPadding = 14.dp,
                headerGap = 8.dp,
                rowGap = 6.dp,
                columnGap = 16.dp,
                rowHeight = 38.dp,
                buttonSize = 30.dp,
                touchWidth = 40.dp,
                dense = true,
            )
        WidgetLayoutKind.COMPACT ->
            BoardSpec(
                maxVisible = 1,
                columns = 1,
                horizontalPadding = 14.dp,
                verticalPadding = 10.dp,
                headerGap = 2.dp,
                rowGap = 0.dp,
                columnGap = 0.dp,
                rowHeight = 38.dp,
                buttonSize = 28.dp,
                touchWidth = 38.dp,
                dense = true,
            )
    }

/**
 * The smallest strip focuses on the single most urgent active spool
 * (low stock first, then lowest remaining weight), vertically centered.
 */
@Composable
private fun CompactWidget(
    summary: WidgetSummary,
    palette: WidgetPalette,
) {
    val context = LocalContext.current
    val openInventory = openInventoryAction(context)
    val first = summary.spools.firstOrNull()
    val spec = boardSpec(WidgetLayoutKind.COMPACT)
    // Separate the glass background container from the padded content Column so
    // OEM launchers (such as ColorOS) never drop padding against corner clipping.
    Box(
        modifier =
            GlanceModifier
                .fillMaxSize()
                .glacierGlass(compact = true, palette = palette),
    ) {
        Column(
            modifier =
                GlanceModifier
                    .fillMaxSize()
                    .padding(horizontal = spec.horizontalPadding, vertical = spec.verticalPadding),
        ) {
            WidgetHeader(
                summary = summary,
                openInventory = openInventory,
                compact = true,
                dense = true,
                palette = palette,
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            if (first == null) {
                EmptyShelf(
                    openInventory = openInventory,
                    dense = true,
                    palette = palette,
                    modifier = GlanceModifier.fillMaxWidth(),
                )
            } else {
                SpoolRow(
                    spool = first,
                    detailAction = openSpoolAction(context, first.id),
                    logAction = logSpoolAction(context, first.id),
                    dense = true,
                    rowHeight = spec.rowHeight,
                    buttonSize = spec.buttonSize,
                    touchWidth = spec.touchWidth,
                    palette = palette,
                    modifier = GlanceModifier.fillMaxWidth(),
                )
            }
            Spacer(modifier = GlanceModifier.defaultWeight())
        }
    }
}

@Composable
private fun SpoolBoard(
    summary: WidgetSummary,
    spec: BoardSpec,
    palette: WidgetPalette,
) {
    val context = LocalContext.current
    val openInventory = openInventoryAction(context)
    val visible = summary.spools.take(spec.maxVisible)
    val extra = summary.spools.size - visible.size
    Box(
        modifier =
            GlanceModifier
                .fillMaxSize()
                .glacierGlass(compact = false, palette = palette),
    ) {
        Column(
            modifier =
                GlanceModifier
                    .fillMaxSize()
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
                palette = palette,
            )
            if (summary.spools.isEmpty()) {
                EmptyShelf(
                    openInventory = openInventory,
                    dense = spec.dense,
                    palette = palette,
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                )
            } else {
                if (spec.columns == 1) {
                    if (visible.size == 1) {
                        Spacer(modifier = GlanceModifier.defaultWeight())
                    }
                    visible.forEachIndexed { index, spool ->
                        SpoolRow(
                            spool = spool,
                            detailAction = openSpoolAction(context, spool.id),
                            logAction = logSpoolAction(context, spool.id),
                            dense = spec.dense,
                            rowHeight = spec.rowHeight,
                            buttonSize = spec.buttonSize,
                            touchWidth = spec.touchWidth,
                            palette = palette,
                            topPadding = if (index > 0) spec.rowGap else 0.dp,
                            modifier = GlanceModifier.fillMaxWidth(),
                        )
                    }
                } else {
                    val rowCount = (visible.size + spec.columns - 1) / spec.columns
                    repeat(rowCount) { rowIndex ->
                        Row(
                            modifier =
                                GlanceModifier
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
                                        rowHeight = spec.rowHeight,
                                        buttonSize = spec.buttonSize,
                                        touchWidth = spec.touchWidth,
                                        palette = palette,
                                        modifier = GlanceModifier.defaultWeight(),
                                    )
                                }
                            }
                        }
                    }
                }
                if (extra > 0) {
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    MoreFooter(extraCount = extra, openInventory = openInventory, palette = palette)
                } else {
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    ShelfFooter(openInventory = openInventory, palette = palette)
                }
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
    palette: WidgetPalette,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val first = summary.spools.firstOrNull()
    val statusText: String
    val statusColor: Color
    when {
        first == null -> {
            statusText = ""
            statusColor = palette.muted
        }
        compact && first.lowStock -> {
            statusText = context.getString(R.string.widget_low)
            statusColor = palette.warning
        }
        summary.lowStockCount > 0 && !compact -> {
            statusText = resources.getQuantityString(R.plurals.widget_low_count, summary.lowStockCount, summary.lowStockCount)
            statusColor = palette.warning
        }
        else -> {
            statusText = resources.getQuantityString(R.plurals.widget_active_count, summary.activeCount, summary.activeCount)
            statusColor = palette.muted
        }
    }
    Row(
        modifier =
            GlanceModifier
                .fillMaxWidth()
                .clickable(openInventory)
                .semantics { contentDescription = context.getString(R.string.widget_open_inventory) }
                .padding(bottom = bottomPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Spoolbook",
            modifier = GlanceModifier.defaultWeight(),
            style =
                TextStyle(
                    color = ColorProvider(palette.ink),
                    fontSize = if (compact || dense) 11.sp else 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
            maxLines = 1,
        )
        if (statusText.isNotEmpty()) {
            Spacer(modifier = GlanceModifier.width(8.dp))
            Text(
                text = statusText,
                style =
                    TextStyle(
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
private fun EmptyShelf(
    openInventory: Action,
    dense: Boolean,
    modifier: GlanceModifier,
    palette: WidgetPalette,
) {
    val context = LocalContext.current
    Column(
        modifier =
            modifier
                .clickable(openInventory)
                .semantics { contentDescription = context.getString(R.string.widget_open_inventory_empty) }
                .padding(vertical = if (dense) 2.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = context.getString(R.string.widget_no_active),
            style =
                TextStyle(
                    color = ColorProvider(palette.ink),
                    fontSize = if (dense) 12.sp else 15.sp,
                    fontWeight = FontWeight.Medium,
                ),
            maxLines = 1,
        )
        Spacer(modifier = GlanceModifier.height(2.dp))
        Text(
            text = context.getString(R.string.widget_tap_add),
            style =
                TextStyle(
                    color = ColorProvider(palette.accent),
                    fontSize = if (dense) 10.sp else 12.sp,
                    fontWeight = FontWeight.Medium,
                ),
            maxLines = 1,
        )
    }
}

@Composable
private fun MoreFooter(
    extraCount: Int,
    openInventory: Action,
    palette: WidgetPalette,
) {
    val resources = LocalResources.current
    Text(
        text = resources.getQuantityString(R.plurals.widget_more, extraCount, extraCount),
        modifier =
            GlanceModifier
                .fillMaxWidth()
                .clickable(openInventory)
                .semantics {
                    contentDescription =
                        resources.getQuantityString(R.plurals.widget_more_description, extraCount, extraCount)
                }.padding(top = 2.dp),
        style =
            TextStyle(
                color = ColorProvider(palette.muted),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
            ),
        maxLines = 1,
    )
}

@Composable
private fun ShelfFooter(
    openInventory: Action,
    palette: WidgetPalette,
) {
    val context = LocalContext.current
    Text(
        text = context.getString(R.string.widget_open_shelf),
        modifier =
            GlanceModifier
                .fillMaxWidth()
                .clickable(openInventory)
                .semantics { contentDescription = context.getString(R.string.widget_open_inventory_short) }
                .padding(top = 2.dp),
        style =
            TextStyle(
                color = ColorProvider(palette.accent),
                fontSize = 11.sp,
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
    rowHeight: Dp,
    buttonSize: Dp,
    touchWidth: Dp,
    topPadding: Dp = 0.dp,
    modifier: GlanceModifier = GlanceModifier,
    palette: WidgetPalette,
) {
    val context = LocalContext.current
    val metaColor = if (spool.lowStock) palette.warning else palette.muted
    val rowPadding = if (dense) 1.dp else 2.dp
    val parsedArgb = parseHexColor(spool.colorHex)
    val swatchColor = parsedArgb?.let { Color(it) } ?: palette.line
    val showRim = parsedArgb != null && needsSwatchRim(parsedArgb)

    Row(
        modifier = modifier.padding(top = topPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier =
                GlanceModifier
                    .defaultWeight()
                    .clickable(detailAction)
                    .semantics {
                        contentDescription =
                            context.getString(
                                if (spool.lowStock) {
                                    R.string.widget_open_spool_low_description
                                } else {
                                    R.string.widget_open_spool_description
                                },
                                spool.name,
                                formatWidgetGrams(spool.remainingG),
                                formatStockPercent(spool.percent),
                            )
                    }.padding(top = rowPadding, bottom = rowPadding, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SwatchDot(color = swatchColor, showRim = showRim, palette = palette)
            Spacer(modifier = GlanceModifier.width(if (dense) 8.dp else 10.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = spool.name,
                    style =
                        TextStyle(
                            color = ColorProvider(palette.ink),
                            fontSize = if (dense) 12.sp else 13.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                    maxLines = 1,
                )
                Text(
                    text = "${formatWidgetGrams(spool.remainingG)} · ${formatStockPercent(spool.percent)}",
                    style =
                        TextStyle(
                            color = ColorProvider(metaColor),
                            fontSize = if (dense) 10.sp else 11.sp,
                        ),
                    maxLines = 1,
                )
            }
        }
        Box(
            modifier =
                GlanceModifier
                    .width(touchWidth)
                    .height(rowHeight)
                    .clickable(logAction)
                    .semantics { contentDescription = context.getString(R.string.widget_log_print_description, spool.name) },
            contentAlignment = Alignment.CenterEnd,
        ) {
            Box(
                modifier =
                    GlanceModifier
                        .width(buttonSize)
                        .height(buttonSize)
                        .cobaltGlass(palette),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "+",
                    style =
                        TextStyle(
                            color = ColorProvider(palette.onAccent),
                            fontSize = if (dense) 15.sp else 16.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Renders a 10dp swatch dot slot so names align cleanly across rows. Dark
 * filament colors get a subtle outer rim so they stay visible on the ink surface.
 */
@Composable
private fun SwatchDot(
    color: Color,
    showRim: Boolean,
    palette: WidgetPalette,
) {
    Box(
        modifier =
            GlanceModifier
                .width(10.dp)
                .height(10.dp)
                .cornerRadius(5.dp)
                .then(
                    if (showRim) {
                        GlanceModifier.background(ColorProvider(palette.swatchRim))
                    } else {
                        GlanceModifier
                    },
                ),
        contentAlignment = Alignment.Center,
    ) {
        val innerSize = if (showRim) 8.dp else 9.dp
        val innerRadius = if (showRim) 4.dp else 4.5.dp
        Box(
            modifier =
                GlanceModifier
                    .width(innerSize)
                    .height(innerSize)
                    .cornerRadius(innerRadius)
                    .background(ColorProvider(color)),
        ) {}
    }
}

private fun openSpoolAction(
    context: Context,
    spoolId: String,
): Action =
    actionStartActivity(
        Intent(context, MainActivity::class.java)
            .putExtra(WidgetIntents.EXTRA_WIDGET_ACTION, WidgetIntents.ACTION_OPEN_SPOOL)
            .putExtra(WidgetIntents.EXTRA_WIDGET_SPOOL_ID, spoolId),
    )

private fun openInventoryAction(context: Context): Action =
    actionStartActivity(
        Intent(context, MainActivity::class.java)
            .putExtra(WidgetIntents.EXTRA_WIDGET_ACTION, WidgetIntents.ACTION_OPEN_INVENTORY),
    )

private fun logSpoolAction(
    context: Context,
    spoolId: String,
): Action =
    actionStartActivity(
        Intent(context, MainActivity::class.java)
            .putExtra(WidgetIntents.EXTRA_WIDGET_ACTION, WidgetIntents.ACTION_LOG_PRINT)
            .putExtra(WidgetIntents.EXTRA_WIDGET_SPOOL_ID, spoolId),
    )
