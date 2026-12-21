package com.spoolbook.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.spoolbook.app.domain.AdjustmentKind
import com.spoolbook.app.domain.EntryType
import com.spoolbook.app.domain.LedgerLine
import com.spoolbook.app.domain.buildLedger
import com.spoolbook.app.domain.effectiveMaterial
import com.spoolbook.app.domain.formatGramsCompact
import com.spoolbook.app.domain.formatMoney
import com.spoolbook.app.domain.progressPercent
import com.spoolbook.app.domain.stockStatus
import com.spoolbook.app.ui.InventoryViewModel
import com.spoolbook.app.ui.components.ConfirmDialog
import com.spoolbook.app.ui.components.EmptyState
import com.spoolbook.app.ui.components.LoadingScreen
import com.spoolbook.app.ui.components.MessageBanner
import com.spoolbook.app.ui.components.PrimaryActionButton
import com.spoolbook.app.ui.components.ScreenTopBar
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
import com.spoolbook.app.ui.theme.BrandInk
import com.spoolbook.app.ui.theme.BrandLime
import kotlinx.coroutines.launch

private enum class DetailAction { ARCHIVE, RESTORE, DELETE }

private val HeroMuted = Color(0xFFB9C9BD)

@Composable
fun SpoolDetailScreen(
    viewModel: InventoryViewModel,
    spoolId: String,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onLogPrint: (String) -> Unit,
    onAdjust: (String) -> Unit,
    onEditPrint: (String) -> Unit,
    onEditAdjustment: (String) -> Unit,
) {
    val snapshot by viewModel.inventory.collectAsState()
    val scope = rememberCoroutineScope()
    var menuOpen by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<DetailAction?>(null) }
    var working by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val current = snapshot
    if (current == null) {
        LoadingScreen()
        return
    }
    val spool = current.spools.firstOrNull { it.id == spoolId }
    if (spool == null) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = { ScreenTopBar(title = "Spool details", onBack = onBack) },
        ) { inner ->
            Box(modifier = Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = Icons.Outlined.History,
                    title = "Spool not found",
                    message = "This spool may have been deleted. Head back to your inventory to see what's on the shelf.",
                    actionLabel = "Back to inventory",
                    onAction = onBack,
                )
            }
        }
        return
    }

    val prints = remember(current.prints, spool.id) { current.prints.filter { it.spoolId == spool.id } }
    val adjustments = remember(current.adjustments, spool.id) { current.adjustments.filter { it.spoolId == spool.id } }
    val ledger = remember(spool, prints, adjustments) { buildLedger(spool, prints, adjustments) }
    val archived = spool.archivedAt != null
    val status = spool.stockStatus(ledger.balanceG)
    val subtitle = listOfNotNull(spool.brand, effectiveMaterial(spool), spool.color).joinToString(" · ").ifBlank { "Filament spool" }
    val currency = spool.purchaseCurrency

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ScreenTopBar(
                title = "Spool details",
                onBack = onBack,
                actions = {
                    Box {
                        IconButton(onClick = { menuOpen = true }, enabled = !working) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = "Spool actions")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Edit spool") },
                                onClick = {
                                    menuOpen = false
                                    feedback = null
                                    errorMessage = null
                                    onEdit(spool.id)
                                },
                                leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                            )
                            DropdownMenuItem(
                                text = { Text(if (archived) "Restore spool" else "Archive spool") },
                                onClick = {
                                    menuOpen = false
                                    feedback = null
                                    errorMessage = null
                                    pendingAction = if (archived) DetailAction.RESTORE else DetailAction.ARCHIVE
                                },
                                leadingIcon = {
                                    Icon(if (archived) Icons.Outlined.Restore else Icons.Outlined.Archive, contentDescription = null)
                                },
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Delete spool", color = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    menuOpen = false
                                    feedback = null
                                    errorMessage = null
                                    pendingAction = DetailAction.DELETE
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (archived) {
                            PrimaryActionButton(
                                text = "Restore to inventory",
                                onClick = { pendingAction = DetailAction.RESTORE },
                                modifier = Modifier.weight(1f),
                                enabled = !working,
                                icon = Icons.Outlined.Restore,
                            )
                        } else {
                            OutlinedButton(
                                onClick = { onAdjust(spool.id) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp),
                                enabled = !working,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                            ) {
                                Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(19.dp))
                                Spacer(Modifier.width(7.dp))
                                Text("Adjust", style = MaterialTheme.typography.labelLarge)
                            }
                            PrimaryActionButton(
                                text = "Log print",
                                onClick = { onLogPrint(spool.id) },
                                modifier = Modifier.weight(1f),
                                enabled = !working,
                                icon = Icons.Outlined.Add,
                            )
                        }
                    }
                }
            }
        },
    ) { inner ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (feedback != null || errorMessage != null) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        feedback?.let { MessageBanner(it) }
                        errorMessage?.let { MessageBanner(it, isError = true) }
                    }
                }
            }
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(BrandInk)
                        .padding(20.dp),
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        SpoolColorSwatch(color = spool.color, size = 66.dp, corner = 21.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = spool.name,
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color(0xFFFBFCF8),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = HeroMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(8.dp))
                            StatusChip(status, onDark = true)
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "On hand",
                                style = MaterialTheme.typography.bodySmall,
                                color = HeroMuted,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = formatGramsCompact(ledger.balanceG),
                                style = MaterialTheme.typography.headlineLarge,
                                color = Color(0xFFFBFCF8),
                            )
                            Text(
                                text = "Started at ${formatGramsCompact(spool.initialWeightG)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = HeroMuted,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Remaining",
                                style = MaterialTheme.typography.bodySmall,
                                color = HeroMuted,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${progressPercent(spool.initialWeightG, ledger.balanceG).toInt()}%",
                                style = MaterialTheme.typography.titleLarge,
                                color = BrandLime,
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    WeightProgress(
                        fraction = (ledger.balanceG / spool.initialWeightG).toFloat().takeIf { it.isFinite() } ?: 0f,
                        modifier = Modifier.fillMaxWidth(),
                        color = BrandLime,
                        trackColor = Color.White.copy(alpha = 0.16f),
                        height = 8.dp,
                    )
                    Spacer(Modifier.height(20.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HeroMetric(label = "Printed", value = formatGramsCompact(ledger.totalPrintedG), modifier = Modifier.weight(1f))
                        HeroMetric(
                            label = "Est. cost",
                            value = ledger.estimatedCost?.let { formatMoney(it, currency) } ?: "—",
                            modifier = Modifier.weight(1f),
                        )
                        HeroMetric(label = "Prints", value = ledger.printCount.toString(), modifier = Modifier.weight(1f))
                    }
                }
            }
            if (archived) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                        ) {
                            Icon(Icons.Outlined.Archive, contentDescription = null, modifier = Modifier.size(19.dp))
                            Text(
                                text = "Archived spools keep their history but are excluded from active stock totals.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("Spool profile")
                    SurfaceCard {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                            DetailRow("Material", effectiveMaterial(spool))
                            DetailRow("Color", spool.color ?: "Not set")
                            DetailRow("Starting weight", formatGramsCompact(spool.initialWeightG))
                            spool.brand?.takeIf { it.isNotBlank() }?.let { DetailRow("Brand", it) }
                            spool.purchaseDate?.let { DetailRow("Purchased", formatLocalDate(it)) }
                            spool.purchasePrice?.let { DetailRow("Purchase price", formatMoney(it, currency)) }
                            if (!spool.notes.isNullOrBlank()) {
                                DetailRow("Notes", spool.notes, showDivider = false)
                            }
                        }
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SectionLabel("Ledger")
                    Text(
                        text = "${ledger.entries.size} ${if (ledger.entries.size == 1) "entry" else "entries"}",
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
                            title = "A fresh spool",
                            message = if (archived) "No prints or adjustments were recorded before it was archived."
                            else "Nothing logged yet. Record your first print or adjust the starting weight to begin its ledger.",
                        )
                    }
                }
            } else {
                items(ledger.entries.reversed(), key = { "${it.activity.type}:${it.activity.id}" }) { line ->
                    LedgerCard(
                        line = line,
                        currency = currency,
                        enabled = !working,
                        onClick = {
                            feedback = null
                            errorMessage = null
                            when (line.activity.type) {
                                EntryType.PRINT -> onEditPrint(line.activity.id)
                                EntryType.ADJUSTMENT -> onEditAdjustment(line.activity.id)
                            }
                        },
                    )
                }
            }
        }
    }

    pendingAction?.let { action ->
        val (title, message, confirmLabel) = when (action) {
            DetailAction.ARCHIVE -> Triple(
                "Archive this spool?",
                "${spool.name} will leave your active shelf and be hidden from new print and stock-adjustment forms. Its full history stays available, and you can restore it anytime.",
                "Archive spool",
            )
            DetailAction.RESTORE -> Triple(
                "Restore this spool?",
                "${spool.name} will return to your active shelf and be available for new prints and stock adjustments again.",
                "Restore spool",
            )
            DetailAction.DELETE -> Triple(
                "Delete this spool permanently?",
                "\"${spool.name}\" and its ${prints.size} print ${if (prints.size == 1) "entry" else "entries"} plus ${adjustments.size} ${if (adjustments.size == 1) "adjustment" else "adjustments"} will be removed. This can't be undone.",
                "Delete spool",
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
                    val result = when (action) {
                        DetailAction.ARCHIVE -> viewModel.setArchived(spool.id, archived = true)
                        DetailAction.RESTORE -> viewModel.setArchived(spool.id, archived = false)
                        DetailAction.DELETE -> viewModel.deleteSpool(spool.id)
                    }
                    working = false
                    result.onSuccess {
                        when (action) {
                            DetailAction.ARCHIVE -> feedback = "Spool archived. You can restore it from your inventory anytime."
                            DetailAction.RESTORE -> feedback = "Spool restored to your active shelf."
                            DetailAction.DELETE -> onBack()
                        }
                    }.onFailure {
                        errorMessage = it.message ?: "Couldn't update that spool."
                    }
                }
            },
            onDismiss = { pendingAction = null },
        )
    }
}

@Composable
private fun HeroMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = HeroMuted,
        )
        Spacer(Modifier.height(1.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = Color(0xFFFBFCF8),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String, showDivider: Boolean = true) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 11.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                text = label,
                modifier = Modifier.width(112.dp),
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
    currency: String?,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val activity = line.activity
    val isPrint = activity.type == EntryType.PRINT
    val title = if (isPrint) activity.projectName.orEmpty() else activity.reason.orEmpty()
    val detail = if (isPrint) {
        val cost = line.estimatedCost?.let { " · ${formatMoney(it, currency)}" }.orEmpty()
        "${formatPrintDetail(activity.quantity ?: 0, activity.gramsPerItem ?: 0.0)}$cost"
    } else if (activity.adjustmentKind == AdjustmentKind.SET) {
        "${adjustmentKindLabel(activity.adjustmentKind)} to ${formatGramsCompact(activity.amountG ?: 0.0)}"
    } else {
        adjustmentKindLabel(activity.adjustmentKind)
    }
    SurfaceCard(onClick = if (enabled) onClick else null) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(36.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isPrint) Icons.Outlined.Print else Icons.Outlined.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = if (isPrint) BrandInk else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isPrint) formatPrintUsage(-line.effectG) else formatSignedGrams(line.effectG),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = when {
                        line.effectG > 0.0 -> MaterialTheme.colorScheme.primary
                        line.effectG < 0.0 -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatDateTime(activity.occurredAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Balance ${formatGramsCompact(line.runningBalanceG)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.End,
                )
            }
            if (!activity.notes.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = activity.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
