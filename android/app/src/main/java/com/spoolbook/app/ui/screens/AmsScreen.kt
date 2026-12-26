package com.spoolbook.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import com.spoolbook.app.domain.AmsGroup
import com.spoolbook.app.domain.PrintRecord
import com.spoolbook.app.domain.Spool
import com.spoolbook.app.domain.activeSpools
import com.spoolbook.app.domain.estimatedPrintCost
import com.spoolbook.app.domain.formatGramsCompact
import com.spoolbook.app.domain.formatPrice
import com.spoolbook.app.domain.printTotalG
import com.spoolbook.app.ui.InventoryViewModel
import com.spoolbook.app.ui.components.AppTab
import com.spoolbook.app.ui.components.BrandTopBar
import com.spoolbook.app.ui.components.ConfirmDialog
import com.spoolbook.app.ui.components.EmptyState
import com.spoolbook.app.ui.components.GlassIconActionButton
import com.spoolbook.app.ui.components.LoadingScreen
import com.spoolbook.app.ui.components.MessageBanner
import com.spoolbook.app.ui.components.SectionLabel
import com.spoolbook.app.ui.components.SpoolColorSwatch
import com.spoolbook.app.ui.components.SpoolbookBottomBar
import com.spoolbook.app.ui.components.SurfaceCard
import com.spoolbook.app.ui.components.formatDateTime
import com.spoolbook.app.ui.components.formatPrintUsage
import kotlinx.coroutines.launch

@Composable
fun AmsScreen(
    viewModel: InventoryViewModel,
    onOpenInventory: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenAnalysis: () -> Unit,
    onOpenSettings: () -> Unit,
    onCreateGroup: () -> Unit,
    onEditGroup: (String) -> Unit,
    onLogAmsPrint: (String?) -> Unit,
    onEditAmsPrint: (String) -> Unit,
) {
    val snapshot by viewModel.inventory.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var pendingDeleteGroup by remember { mutableStateOf<AmsGroup?>(null) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }

    val current =
        snapshot ?: run {
            LoadingScreen()
            return
        }

    val active = remember(current.spools) { activeSpools(current.spools) }
    val recentAmsPrints =
        remember(current.amsPrintsById) {
            current.amsPrintsById.entries
                .sortedByDescending { (_, rows) -> rows.maxOf { it.printedAt } }
                .take(8)
        }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = { BrandTopBar() },
        ) { inner ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(inner),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            stringResource(R.string.ams_title),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        if (active.isNotEmpty()) {
                            GlassIconActionButton(
                                icon = Icons.Outlined.Add,
                                label = stringResource(R.string.ams_new_group),
                                onClick = onCreateGroup,
                            )
                            GlassIconActionButton(
                                icon = Icons.Outlined.Print,
                                label = stringResource(R.string.ams_log_print),
                                onClick = { onLogAmsPrint(null) },
                                primary = true,
                            )
                        }
                    }
                }

                if (feedback != null || errorMessage != null) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            feedback?.let { MessageBanner(it) }
                            errorMessage?.let { MessageBanner(it, isError = true) }
                        }
                    }
                }

                if (active.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Outlined.Layers,
                            title = stringResource(R.string.no_active_spools_title),
                            message = stringResource(R.string.ams_no_spools_message),
                            actionLabel = stringResource(R.string.back_to_inventory),
                            onAction = onOpenInventory,
                        )
                    }
                } else {
                    item {
                        Spacer(Modifier.height(2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            SectionLabel(stringResource(R.string.ams_groups_section))
                            Text(
                                text = pluralStringResource(R.plurals.ams_group_count, current.amsGroups.size, current.amsGroups.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (current.amsGroups.isEmpty()) {
                        item {
                            SurfaceCard {
                                EmptyState(
                                    icon = Icons.Outlined.Layers,
                                    title = stringResource(R.string.ams_no_groups_title),
                                    message = stringResource(R.string.ams_no_groups_message),
                                    actionLabel = stringResource(R.string.ams_new_group),
                                    onAction = onCreateGroup,
                                )
                            }
                        }
                    } else {
                        items(current.amsGroups, key = { it.id }) { group ->
                            AmsGroupCard(
                                group = group,
                                spoolsById = current.spoolsById,
                                remainingBySpoolId = current.remainingBySpoolId,
                                enabled = !working,
                                onPrintWithGroup = { onLogAmsPrint(group.id) },
                                onEdit = { onEditGroup(group.id) },
                                onDelete = { pendingDeleteGroup = group },
                            )
                        }
                    }

                    if (recentAmsPrints.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(4.dp))
                            SectionLabel(stringResource(R.string.ams_recent_prints))
                        }
                        items(recentAmsPrints, key = { it.key }) { (amsPrintId, rows) ->
                            RecentAmsPrintCard(
                                rows = rows,
                                spoolsById = current.spoolsById,
                                onClick = { onEditAmsPrint(amsPrintId) },
                            )
                        }
                    }
                }
            }
        }
        SpoolbookBottomBar(
            selected = AppTab.AMS,
            onSelect = { tab ->
                when (tab) {
                    AppTab.INVENTORY -> onOpenInventory()
                    AppTab.AMS -> Unit
                    AppTab.HISTORY -> onOpenHistory()
                    AppTab.ANALYSIS -> onOpenAnalysis()
                    AppTab.SETTINGS -> onOpenSettings()
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    pendingDeleteGroup?.let { group ->
        val deletedMsg = stringResource(R.string.ams_group_deleted)
        val deleteFailedMsg = stringResource(R.string.ams_delete_group_failed)
        ConfirmDialog(
            title = stringResource(R.string.ams_delete_group_title),
            message = stringResource(R.string.ams_delete_group_message, group.name),
            confirmLabel = stringResource(R.string.delete),
            destructive = true,
            onConfirm = {
                pendingDeleteGroup = null
                scope.launch {
                    working = true
                    val result = viewModel.deleteAmsGroup(group.id)
                    working = false
                    result
                        .onSuccess {
                            feedback = deletedMsg
                            errorMessage = null
                        }.onFailure {
                            errorMessage = it.message ?: deleteFailedMsg
                        }
                }
            },
            onDismiss = { pendingDeleteGroup = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AmsGroupCard(
    group: AmsGroup,
    spoolsById: Map<String, Spool>,
    remainingBySpoolId: Map<String, Double>,
    enabled: Boolean,
    onPrintWithGroup: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var menuOpen by remember { mutableStateOf(false) }

    SurfaceCard {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 10.dp, top = 14.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = group.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = pluralStringResource(R.plurals.spool_count, group.spoolIds.size, group.spoolIds.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onPrintWithGroup, enabled = enabled) {
                    Icon(
                        Icons.Outlined.Print,
                        contentDescription = stringResource(R.string.ams_print_with_group),
                        tint = colors.primary,
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }, enabled = enabled) {
                        Icon(
                            Icons.Outlined.MoreVert,
                            contentDescription = stringResource(R.string.ams_group_actions),
                            tint = colors.onSurfaceVariant,
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.edit)) },
                            onClick = {
                                menuOpen = false
                                onEdit()
                            },
                            leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.delete), color = colors.error) },
                            onClick = {
                                menuOpen = false
                                onDelete()
                            },
                            leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = colors.error) },
                        )
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(end = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                group.spoolIds.forEachIndexed { index, spoolId ->
                    val spool = spoolsById[spoolId]
                    val remaining = remainingBySpoolId[spoolId]
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.surfaceVariant,
                        border = BorderStroke(1.dp, colors.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "#${index + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                            )
                            SpoolColorSwatch(color = spool?.color, size = 16.dp)
                            Text(
                                text = spool?.name ?: stringResource(R.string.unavailable_spool),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (spool == null || spool.archivedAt != null) colors.onSurfaceVariant else colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (remaining != null) {
                                Text(
                                    text = formatGramsCompact(remaining),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentAmsPrintCard(
    rows: List<PrintRecord>,
    spoolsById: Map<String, Spool>,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val first = rows.first()
    val totalG = rows.sumOf(::printTotalG)
    val pricedCosts = rows.mapNotNull { row -> spoolsById[row.spoolId]?.let { estimatedPrintCost(row, it) } }
    val costText =
        if (pricedCosts.isNotEmpty()) {
            " · ${formatPrice(pricedCosts.sum())}"
        } else {
            ""
        }
    SurfaceCard(onClick = onClick) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier =
                        Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.Layers,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(17.dp),
                    )
                }
                Spacer(Modifier.width(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = first.projectName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text =
                            "${pluralStringResource(R.plurals.spool_count, rows.size, rows.size)} · " +
                                "${stringResource(R.string.ams_quantity_short, first.quantity)}$costText",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = formatPrintUsage(totalG),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 43.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    rows.take(6).forEach { row ->
                        SpoolColorSwatch(color = spoolsById[row.spoolId]?.color, size = 16.dp)
                    }
                    if (rows.size > 6) {
                        Text(
                            text = "+${rows.size - 6}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = formatDateTime(first.printedAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}
