package com.spoolbook.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.spoolbook.app.R
import com.spoolbook.app.domain.EntryType
import com.spoolbook.app.domain.LedgerLine
import com.spoolbook.app.domain.SpoolLedger
import com.spoolbook.app.domain.buildLedger
import com.spoolbook.app.domain.effectiveMaterial
import com.spoolbook.app.domain.formatGramsCompact
import com.spoolbook.app.domain.formatPrice
import com.spoolbook.app.domain.formatStockPercent
import com.spoolbook.app.domain.stockPercent
import com.spoolbook.app.domain.stockStatus
import com.spoolbook.app.ui.InventoryViewModel
import com.spoolbook.app.ui.components.ConfirmDialog
import com.spoolbook.app.ui.components.EmptyState
import com.spoolbook.app.ui.components.LoadingScreen
import com.spoolbook.app.ui.components.MessageBanner
import com.spoolbook.app.ui.components.PrimaryActionButton
import com.spoolbook.app.ui.components.ScreenTopBar
import com.spoolbook.app.ui.components.SecondaryActionButton
import com.spoolbook.app.ui.components.SectionLabel
import com.spoolbook.app.ui.components.SpoolColorSwatch
import com.spoolbook.app.ui.components.StatusChip
import com.spoolbook.app.ui.components.SurfaceCard
import com.spoolbook.app.ui.components.WeightProgress
import com.spoolbook.app.ui.components.adjustmentKindLabel
import com.spoolbook.app.ui.components.formatDateTime
import com.spoolbook.app.ui.components.formatLocalDate
import com.spoolbook.app.ui.components.formatPrintDetail
import com.spoolbook.app.ui.components.formatPrintUsage
import com.spoolbook.app.ui.components.formatSignedGrams
import kotlinx.coroutines.launch

private enum class DetailAction { ARCHIVE, RESTORE, DELETE }

private data class PendingDetailAction(
    val action: DetailAction,
    val expectedRevision: Long,
)

@Composable
fun SpoolDetailScreen(
    viewModel: InventoryViewModel,
    spoolId: String,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onLogPrint: (String) -> Unit,
    onAdjust: (String) -> Unit,
    onEditPrint: (String) -> Unit,
    onEditAmsPrint: (String) -> Unit,
    onEditAdjustment: (String) -> Unit,
) {
    val snapshot by viewModel.inventory.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var menuOpen by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<PendingDetailAction?>(null) }
    var working by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val current = snapshot
    if (current == null) {
        LoadingScreen()
        return
    }
    val spool = current.spoolsById[spoolId]
    if (spool == null) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = { ScreenTopBar(title = stringResource(R.string.spool), onBack = onBack) },
        ) { inner ->
            Box(modifier = Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = Icons.Outlined.History,
                    title = stringResource(R.string.spool_not_found),
                    message = stringResource(R.string.spool_not_found_message),
                    actionLabel = stringResource(R.string.back_to_inventory),
                    onAction = onBack,
                )
            }
        }
        return
    }

    val prints = remember(current.prints, spool.id) { current.prints.filter { it.spoolId == spool.id } }
    val adjustments = remember(current.adjustments, spool.id) { current.adjustments.filter { it.spoolId == spool.id } }
    val ledger = current.ledgers[spool.id] ?: buildLedger(spool, prints, adjustments)
    val archived = spool.archivedAt != null
    val status = spool.stockStatus(ledger.balanceG)
    val subtitle = listOfNotNull(effectiveMaterial(spool), spool.brand?.takeIf { it.isNotBlank() }).joinToString(" · ")

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            ScreenTopBar(
                title = spool.name,
                onBack = onBack,
                actions = {
                    Box {
                        IconButton(onClick = { menuOpen = true }, enabled = !working) {
                            Icon(
                                Icons.Outlined.MoreVert,
                                contentDescription = stringResource(R.string.spool_actions),
                                tint = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.edit_spool)) },
                                onClick = {
                                    menuOpen = false
                                    feedback = null
                                    errorMessage = null
                                    onEdit(spool.id)
                                },
                                leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(if (archived) R.string.restore_spool else R.string.archive_spool)) },
                                onClick = {
                                    menuOpen = false
                                    feedback = null
                                    errorMessage = null
                                    pendingAction =
                                        PendingDetailAction(
                                            action = if (archived) DetailAction.RESTORE else DetailAction.ARCHIVE,
                                            expectedRevision = spool.revision,
                                        )
                                },
                                leadingIcon = {
                                    Icon(if (archived) Icons.Outlined.Restore else Icons.Outlined.Archive, contentDescription = null)
                                },
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.delete_spool), color = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    menuOpen = false
                                    feedback = null
                                    errorMessage = null
                                    pendingAction = PendingDetailAction(DetailAction.DELETE, spool.revision)
                                },
                                leadingIcon = {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                },
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column(modifier = Modifier.navigationBarsPadding()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (archived) {
                            PrimaryActionButton(
                                text = stringResource(R.string.restore_spool),
                                onClick = { pendingAction = PendingDetailAction(DetailAction.RESTORE, spool.revision) },
                                modifier = Modifier.weight(1f),
                                enabled = !working,
                                icon = Icons.Outlined.Restore,
                            )
                        } else {
                            SecondaryActionButton(
                                text = stringResource(R.string.adjust_stock),
                                onClick = { onAdjust(spool.id) },
                                modifier = Modifier.weight(1f),
                                enabled = !working,
                                icon = Icons.Outlined.Tune,
                            )
                            PrimaryActionButton(
                                text = stringResource(R.string.log_print),
                                onClick = { onLogPrint(spool.id) },
                                modifier = Modifier.weight(1f),
                                enabled = !working,
                                icon = Icons.Outlined.Print,
                            )
                        }
                    }
                }
            }
        },
    ) { inner ->
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(inner),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (feedback != null || errorMessage != null) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        feedback?.let { MessageBanner(it) }
                        errorMessage?.let { MessageBanner(it, isError = true) }
                    }
                }
            }
            if (archived) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Outlined.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                stringResource(R.string.stock_changes_disabled),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
            item {
                SpoolSummaryCard(spool, ledger, subtitle, status)
            }
            item {
                SectionLabel(stringResource(R.string.details))
            }
            item {
                SurfaceCard {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        DetailRow(stringResource(R.string.material), effectiveMaterial(spool))
                        DetailRow(stringResource(R.string.color), spool.color ?: stringResource(R.string.not_set))
                        if (spool.labels.isNotEmpty()) {
                            DetailRow(stringResource(R.string.labels), spool.labels.joinToString(", "))
                        }
                        DetailRow(stringResource(R.string.starting_weight), formatGramsCompact(spool.initialWeightG))
                        spool.purchaseDate?.let { DetailRow(stringResource(R.string.purchased), formatLocalDate(it)) }
                        spool.purchasePrice?.let { DetailRow(stringResource(R.string.purchase_price), formatPrice(it)) }
                        if (!spool.notes.isNullOrBlank()) {
                            DetailRow(stringResource(R.string.notes), spool.notes, showDivider = false)
                        }
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SectionLabel(stringResource(R.string.activity))
                    Text(
                        text = pluralStringResource(R.plurals.entry_count, ledger.entries.size, ledger.entries.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (ledger.entries.isEmpty()) {
                item {
                    SurfaceCard {
                        EmptyState(
                            icon = Icons.Outlined.History,
                            title = stringResource(R.string.no_activity_title),
                            message = stringResource(R.string.no_activity_message),
                        )
                    }
                }
            } else {
                items(ledger.entries.reversed(), key = { "${it.activity.type}:${it.activity.id}" }) { line ->
                    LedgerCard(
                        line = line,
                        enabled = !working,
                        onClick = {
                            feedback = null
                            errorMessage = null
                            when (line.activity.type) {
                                EntryType.PRINT -> {
                                    val batchId = line.activity.amsPrintId
                                    if (!batchId.isNullOrBlank()) {
                                        onEditAmsPrint(batchId)
                                    } else {
                                        onEditPrint(line.activity.id)
                                    }
                                }
                                EntryType.ADJUSTMENT -> onEditAdjustment(line.activity.id)
                            }
                        },
                    )
                }
            }
        }
    }

    pendingAction?.let { pending ->
        val action = pending.action
        val archivedFeedback = stringResource(R.string.spool_archived)
        val restoredFeedback = stringResource(R.string.spool_restored)
        val updateFailed = stringResource(R.string.update_spool_failed)
        val (title, message, confirmLabel) =
            when (action) {
                DetailAction.ARCHIVE ->
                    Triple(
                        stringResource(R.string.archive_spool_title),
                        stringResource(R.string.archive_spool_message, spool.name),
                        stringResource(R.string.archive_spool),
                    )
                DetailAction.RESTORE ->
                    Triple(
                        stringResource(R.string.restore_spool_title),
                        stringResource(R.string.restore_spool_message, spool.name),
                        stringResource(R.string.restore_spool),
                    )
                DetailAction.DELETE ->
                    Triple(
                        stringResource(R.string.delete_spool_title),
                        stringResource(
                            R.string.delete_spool_message,
                            spool.name,
                            pluralStringResource(R.plurals.print_count, prints.size, prints.size),
                            pluralStringResource(R.plurals.adjustment_count, adjustments.size, adjustments.size),
                        ),
                        stringResource(R.string.delete_spool),
                    )
            }
        ConfirmDialog(
            title = title,
            message = message,
            confirmLabel = confirmLabel,
            destructive = action == DetailAction.DELETE,
            onConfirm = {
                pendingAction = null
                scope.launch {
                    working = true
                    val result =
                        when (action) {
                            DetailAction.ARCHIVE ->
                                viewModel.setArchived(spool.id, archived = true, pending.expectedRevision)
                            DetailAction.RESTORE ->
                                viewModel.setArchived(spool.id, archived = false, pending.expectedRevision)
                            DetailAction.DELETE -> viewModel.deleteSpool(spool.id, pending.expectedRevision)
                        }
                    working = false
                    result
                        .onSuccess {
                            when (action) {
                                DetailAction.ARCHIVE -> feedback = archivedFeedback
                                DetailAction.RESTORE -> feedback = restoredFeedback
                                DetailAction.DELETE -> onBack()
                            }
                        }.onFailure {
                            errorMessage = it.message ?: updateFailed
                        }
                }
            },
            onDismiss = { pendingAction = null },
        )
    }
}

@Composable
private fun SpoolSummaryCard(
    spool: com.spoolbook.app.domain.Spool,
    ledger: SpoolLedger,
    subtitle: String,
    status: com.spoolbook.app.domain.StockStatus,
) {
    val colors = MaterialTheme.colorScheme
    val belowZero = ledger.balanceG < 0.0
    val percentLabel = formatStockPercent(stockPercent(spool.initialWeightG, ledger.balanceG))
    SurfaceCard {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SpoolColorSwatch(color = spool.color, size = 30.dp)
                Text(
                    subtitle.ifBlank { stringResource(R.string.filament_spool_fallback) },
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                StatusChip(status)
            }
            Spacer(Modifier.height(14.dp))
            Text(
                stringResource(R.string.remaining),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(3.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    formatGramsCompact(ledger.balanceG),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.displayMedium,
                    color = if (belowZero) colors.error else colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    stringResource(R.string.percent_of_initial, percentLabel, formatGramsCompact(spool.initialWeightG)),
                    modifier = Modifier.padding(bottom = 5.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(10.dp))
            WeightProgress(
                fraction = (ledger.balanceG / spool.initialWeightG).toFloat().takeIf { it.isFinite() } ?: 0f,
                color =
                    when (status) {
                        com.spoolbook.app.domain.StockStatus.BELOW_ZERO -> colors.error
                        com.spoolbook.app.domain.StockStatus.RUNNING_LOW -> colors.tertiary
                        com.spoolbook.app.domain.StockStatus.ARCHIVED -> colors.outline
                        else -> colors.primary
                    },
                height = 6.dp,
            )
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = colors.outlineVariant)
            Spacer(Modifier.height(13.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SummaryMetric(stringResource(R.string.printed), formatGramsCompact(ledger.totalPrintedG), Modifier.weight(1f))
                SummaryMetric(
                    stringResource(R.string.estimated_cost),
                    ledger.estimatedCost?.let(::formatPrice) ?: stringResource(R.string.not_priced),
                    Modifier.weight(1.2f),
                )
                SummaryMetric(stringResource(R.string.prints), ledger.printCount.toString(), Modifier.weight(0.65f))
            }
        }
    }
}

@Composable
private fun SummaryMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(2.dp))
        Text(
            value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    showDivider: Boolean = true,
) {
    Column {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 11.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                text = label,
                modifier = Modifier.width(118.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        if (showDivider) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun LedgerCard(
    line: LedgerLine,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val activity = line.activity
    val colors = MaterialTheme.colorScheme
    val isPrint = activity.type == EntryType.PRINT
    val title = if (isPrint) activity.projectName.orEmpty() else activity.reason.orEmpty()
    val detail =
        if (isPrint) {
            val amsTag = if (!activity.amsPrintId.isNullOrBlank()) "${stringResource(R.string.ams_badge)} · " else ""
            val cost = line.estimatedCost?.let { " · ${formatPrice(it)}" }.orEmpty()
            "$amsTag${formatPrintDetail(activity.quantity ?: 0, activity.gramsPerItem ?: 0.0)}$cost"
        } else {
            adjustmentKindLabel(activity.adjustmentKind, activity.amountG)
        }
    SurfaceCard(onClick = if (enabled) onClick else null) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier =
                        Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isPrint) colors.primaryContainer else colors.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isPrint) Icons.Outlined.Print else Icons.Outlined.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (isPrint) colors.primary else colors.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isPrint) formatPrintUsage(-line.effectG) else formatSignedGrams(line.effectG),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color =
                        when {
                            line.effectG > 0.0 -> colors.secondary
                            else -> colors.onSurface
                        },
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 43.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatDateTime(activity.occurredAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.balance_label, formatGramsCompact(line.runningBalanceG)),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurfaceVariant,
                )
            }
            if (!activity.notes.isNullOrBlank()) {
                Spacer(Modifier.height(7.dp))
                Text(
                    text = activity.notes,
                    modifier = Modifier.padding(start = 43.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurface,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
