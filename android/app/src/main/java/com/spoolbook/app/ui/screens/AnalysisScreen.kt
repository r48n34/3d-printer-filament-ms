package com.spoolbook.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Scale
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.spoolbook.app.R
import com.spoolbook.app.domain.AnalyticsRange
import com.spoolbook.app.domain.BrandBreakdown
import com.spoolbook.app.domain.MaterialBreakdown
import com.spoolbook.app.domain.MonthlyMetric
import com.spoolbook.app.domain.TopProjectMetric
import com.spoolbook.app.domain.TopSpoolMetric
import com.spoolbook.app.domain.computeInventoryAnalytics
import com.spoolbook.app.domain.effectiveMaterial
import com.spoolbook.app.domain.formatGramsCompact
import com.spoolbook.app.domain.formatPrice
import com.spoolbook.app.domain.formatStockPercent
import com.spoolbook.app.ui.InventoryViewModel
import com.spoolbook.app.ui.components.AppTab
import com.spoolbook.app.ui.components.BrandTopBar
import com.spoolbook.app.ui.components.EmptyState
import com.spoolbook.app.ui.components.FilterChipButton
import com.spoolbook.app.ui.components.LoadingScreen
import com.spoolbook.app.ui.components.SectionLabel
import com.spoolbook.app.ui.components.SpoolColorSwatch
import com.spoolbook.app.ui.components.SpoolbookBottomBar
import com.spoolbook.app.ui.components.SurfaceCard
import com.spoolbook.app.ui.components.WeightProgress

private enum class TrendMetric { USAGE, COST }

@Composable
fun AnalysisScreen(
    viewModel: InventoryViewModel,
    onOpenInventory: () -> Unit,
    onOpenAms: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSpool: (String) -> Unit,
) {
    val snapshot by viewModel.inventory.collectAsStateWithLifecycle()
    val current =
        snapshot ?: run {
            LoadingScreen()
            return
        }

    var rangeName by rememberSaveable { mutableStateOf(AnalyticsRange.ALL.name) }
    var metricName by rememberSaveable { mutableStateOf(TrendMetric.USAGE.name) }
    val range = AnalyticsRange.valueOf(rangeName)
    val metric = TrendMetric.valueOf(metricName)
    val unbrandedLabel = stringResource(R.string.analysis_unbranded)

    val analytics =
        remember(current.spools, current.prints, current.ledgers, range, unbrandedLabel) {
            computeInventoryAnalytics(
                spools = current.spools,
                prints = current.prints,
                ledgers = current.ledgers,
                range = range,
                unbrandedLabel = unbrandedLabel,
            )
        }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = { BrandTopBar() },
        ) { inner ->
            LazyColumn(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(inner),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text(
                        stringResource(R.string.tab_analysis),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }

                if (current.spools.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Outlined.BarChart,
                            title = stringResource(R.string.analysis_empty_title),
                            message = stringResource(R.string.analysis_empty_message),
                            actionLabel = stringResource(R.string.back_to_inventory),
                            onAction = onOpenInventory,
                        )
                    }
                } else {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                AnalyticsRange.DAYS_30 to R.string.analysis_range_30d,
                                AnalyticsRange.DAYS_90 to R.string.analysis_range_90d,
                                AnalyticsRange.YEAR_1 to R.string.analysis_range_1y,
                                AnalyticsRange.ALL to R.string.analysis_range_all,
                            ).forEach { (option, labelRes) ->
                                FilterChipButton(
                                    label = stringResource(labelRes),
                                    selected = range == option,
                                    onClick = { rangeName = option.name },
                                )
                            }
                        }
                    }

                    // 2x2 KPI summary cards
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                KpiCard(
                                    label = stringResource(R.string.analysis_filament_used),
                                    value = formatGramsCompact(analytics.totalUsedG),
                                    subtitle =
                                        stringResource(
                                            R.string.analysis_prints_and_items,
                                            pluralStringResource(R.plurals.print_count, analytics.printCount, analytics.printCount),
                                            analytics.totalItemsPrinted,
                                        ),
                                    icon = Icons.Outlined.Print,
                                    modifier = Modifier.weight(1f),
                                )
                                KpiCard(
                                    label = stringResource(R.string.analysis_print_cost),
                                    value =
                                        if (analytics.pricedPrintCount > 0) {
                                            formatPrice(analytics.estimatedPrintCost)
                                        } else {
                                            stringResource(R.string.not_priced)
                                        },
                                    subtitle =
                                        when {
                                            analytics.pricedPrintCount == 0 -> stringResource(R.string.analysis_add_prices_hint)
                                            analytics.unpricedPrintCount > 0 ->
                                                stringResource(
                                                    R.string.analysis_priced_vs_unpriced,
                                                    analytics.pricedPrintCount,
                                                    analytics.unpricedPrintCount,
                                                )
                                            else ->
                                                stringResource(
                                                    R.string.analysis_avg_per_print,
                                                    formatPrice(analytics.estimatedPrintCost / analytics.pricedPrintCount),
                                                )
                                        },
                                    icon = Icons.Outlined.Payments,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                KpiCard(
                                    label = stringResource(R.string.analysis_inventory_spend),
                                    value =
                                        if (analytics.pricedSpoolCount > 0) {
                                            formatPrice(analytics.totalInventorySpend)
                                        } else {
                                            stringResource(R.string.not_priced)
                                        },
                                    subtitle =
                                        analytics.avgPricePerKg?.let { avgKg ->
                                            stringResource(R.string.analysis_avg_per_kg, formatPrice(avgKg))
                                        } ?: stringResource(R.string.analysis_no_priced_spools),
                                    icon = Icons.Outlined.BarChart,
                                    modifier = Modifier.weight(1f),
                                )
                                KpiCard(
                                    label = stringResource(R.string.analysis_active_stock),
                                    value = formatGramsCompact(analytics.totalRemainingG),
                                    subtitle =
                                        stringResource(
                                            R.string.analysis_stock_summary,
                                            analytics.activeSpoolCount,
                                            analytics.lowStockCount + analytics.belowZeroCount,
                                        ),
                                    icon = Icons.Outlined.Scale,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    // Monthly Activity Card
                    item {
                        MonthlyActivityCard(
                            months = analytics.monthly,
                            avgGramsPerPrint = analytics.avgGramsPerPrint,
                            printCount = analytics.printCount,
                            metric = metric,
                            onMetricChange = { metricName = it.name },
                        )
                    }

                    // By Material
                    item {
                        SectionLabel(stringResource(R.string.analysis_by_material))
                    }
                    item {
                        MaterialBreakdownCard(materials = analytics.materials)
                    }

                    // By Brand
                    item {
                        SectionLabel(stringResource(R.string.analysis_by_brand))
                    }
                    item {
                        BrandBreakdownCard(brands = analytics.brands)
                    }

                    // Top Spools
                    if (analytics.topSpools.isNotEmpty()) {
                        item {
                            SectionLabel(stringResource(R.string.analysis_top_spools))
                        }
                        item {
                            TopSpoolsCard(spools = analytics.topSpools, onOpenSpool = onOpenSpool)
                        }
                    }

                    // Top Projects
                    if (analytics.topProjects.isNotEmpty()) {
                        item {
                            SectionLabel(stringResource(R.string.analysis_top_projects))
                        }
                        item {
                            TopProjectsCard(projects = analytics.topProjects)
                        }
                    }
                }
            }
        }
        SpoolbookBottomBar(
            selected = AppTab.ANALYSIS,
            onSelect = { tab ->
                when (tab) {
                    AppTab.INVENTORY -> onOpenInventory()
                    AppTab.AMS -> onOpenAms()
                    AppTab.HISTORY -> onOpenHistory()
                    AppTab.ANALYSIS -> Unit
                    AppTab.SETTINGS -> onOpenSettings()
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun KpiCard(
    label: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    SurfaceCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MonthlyActivityCard(
    months: List<MonthlyMetric>,
    avgGramsPerPrint: Double,
    printCount: Int,
    metric: TrendMetric,
    onMetricChange: (TrendMetric) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val maxVal =
        remember(months, metric) {
            months.maxOfOrNull { if (metric == TrendMetric.USAGE) it.usedG else it.cost } ?: 0.0
        }
    SurfaceCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.analysis_monthly_activity),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface,
                    )
                    Text(
                        text =
                            if (printCount > 0) {
                                stringResource(R.string.analysis_avg_grams_per_print, formatGramsCompact(avgGramsPerPrint))
                            } else {
                                stringResource(R.string.analysis_no_prints_period)
                            },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }

            if (months.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChipButton(
                        label = stringResource(R.string.analysis_metric_usage),
                        selected = metric == TrendMetric.USAGE,
                        onClick = { onMetricChange(TrendMetric.USAGE) },
                    )
                    FilterChipButton(
                        label = stringResource(R.string.analysis_metric_cost),
                        selected = metric == TrendMetric.COST,
                        onClick = { onMetricChange(TrendMetric.COST) },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    months.forEach { month ->
                        val raw = if (metric == TrendMetric.USAGE) month.usedG else month.cost
                        val fraction =
                            if (maxVal > 0.0) {
                                (raw / maxVal).toFloat().coerceIn(if (raw > 0.0) 0.05f else 0f, 1f)
                            } else {
                                0f
                            }
                        Column(
                            modifier = Modifier.width(56.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = if (metric == TrendMetric.USAGE) formatGramsCompact(month.usedG) else formatPrice(month.cost),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                            Box(
                                modifier =
                                    Modifier
                                        .width(34.dp)
                                        .height(110.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colors.surfaceVariant)
                                        .padding(3.dp),
                                contentAlignment = Alignment.BottomCenter,
                            ) {
                                if (fraction > 0f) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .fillMaxHeight(fraction)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(colors.primary, colors.secondary),
                                                    ),
                                                ),
                                    )
                                }
                            }
                            Text(
                                text = month.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MaterialBreakdownCard(materials: List<MaterialBreakdown>) {
    val colors = MaterialTheme.colorScheme
    SurfaceCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            materials.forEach { item ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.material,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface,
                            )
                            val spoolMeta = pluralStringResource(R.plurals.spool_count, item.spoolCount, item.spoolCount)
                            val kgMeta =
                                item.avgPricePerKg?.let { " · ${stringResource(R.string.analysis_per_kg, formatPrice(it))}" }.orEmpty()
                            Text(
                                text = "$spoolMeta$kgMeta",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = stringResource(R.string.analysis_used_amount, formatGramsCompact(item.usedG)),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface,
                            )
                            val leftMeta = stringResource(R.string.analysis_left_amount, formatGramsCompact(item.remainingG))
                            val spendMeta =
                                if (item.totalSpend > 0.0) {
                                    " · ${stringResource(R.string.analysis_spend_amount, formatPrice(item.totalSpend))}"
                                } else {
                                    ""
                                }
                            Text(
                                text = "$leftMeta$spendMeta",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }
                    WeightProgress(
                        fraction = (item.usageSharePercent / 100.0).toFloat(),
                        height = 6.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun BrandBreakdownCard(brands: List<BrandBreakdown>) {
    val colors = MaterialTheme.colorScheme
    SurfaceCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            brands.forEach { item ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.brand,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface,
                            )
                            Text(
                                text = pluralStringResource(R.plurals.spool_count, item.spoolCount, item.spoolCount),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = stringResource(R.string.analysis_used_amount, formatGramsCompact(item.usedG)),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface,
                            )
                            val spendText =
                                if (item.totalSpend > 0.0) {
                                    stringResource(R.string.analysis_spend_amount, formatPrice(item.totalSpend))
                                } else {
                                    stringResource(R.string.not_priced)
                                }
                            Text(
                                text = spendText,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }
                    WeightProgress(
                        fraction = (item.usageSharePercent / 100.0).toFloat(),
                        height = 6.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun TopSpoolsCard(
    spools: List<TopSpoolMetric>,
    onOpenSpool: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    SurfaceCard {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
            spools.forEachIndexed { index, item ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) { onOpenSpool(item.spool.id) }
                            .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SpoolColorSwatch(color = item.spool.color, size = 28.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.spool.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text =
                                "${effectiveMaterial(item.spool)} · " +
                                    "${pluralStringResource(R.plurals.print_count, item.printCount, item.printCount)} · " +
                                    stringResource(R.string.analysis_left_amount, formatStockPercent(item.stockPercent)),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = formatGramsCompact(item.usedG),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                        )
                        Text(
                            text = item.estimatedCost?.let(::formatPrice) ?: stringResource(R.string.not_priced),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
                if (index < spools.lastIndex) {
                    HorizontalDivider(color = colors.outlineVariant)
                }
            }
        }
    }
}

@Composable
private fun TopProjectsCard(projects: List<TopProjectMetric>) {
    val colors = MaterialTheme.colorScheme
    SurfaceCard {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
            projects.forEachIndexed { index, project ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(colors.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Outlined.Inventory2,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = project.projectName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text =
                                stringResource(
                                    R.string.analysis_prints_and_items,
                                    pluralStringResource(R.plurals.print_count, project.printCount, project.printCount),
                                    project.itemCount,
                                ),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = formatGramsCompact(project.usedG),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                        )
                        Text(
                            text = if (project.hasPricedPrints) formatPrice(project.estimatedCost) else stringResource(R.string.not_priced),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
                if (index < projects.lastIndex) {
                    HorizontalDivider(color = colors.outlineVariant)
                }
            }
        }
    }
}
