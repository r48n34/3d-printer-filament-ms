package com.spoolbook.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.spoolbook.app.domain.ActivityItem
import com.spoolbook.app.domain.AdjustmentKind
import com.spoolbook.app.domain.EntryType
import com.spoolbook.app.domain.HistoryFilter
import com.spoolbook.app.domain.buildActivities
import com.spoolbook.app.domain.buildLedger
import com.spoolbook.app.domain.filterHistory
import com.spoolbook.app.domain.formatGramsCompact
import com.spoolbook.app.ui.InventoryViewModel
import com.spoolbook.app.ui.components.AppTab
import com.spoolbook.app.ui.components.EmptyState
import com.spoolbook.app.ui.components.FilterChipButton
import com.spoolbook.app.ui.components.LoadingScreen
import com.spoolbook.app.ui.components.MessageBanner
import com.spoolbook.app.ui.components.OptionalDatePickerField
import com.spoolbook.app.ui.components.PickerField
import com.spoolbook.app.ui.components.ScreenTopBar
import com.spoolbook.app.ui.components.SpoolPickerDialog
import com.spoolbook.app.ui.components.SpoolbookBottomBar
import com.spoolbook.app.ui.components.SurfaceCard
import com.spoolbook.app.ui.components.adjustmentKindLabel
import com.spoolbook.app.ui.components.formatDateTime
import com.spoolbook.app.ui.components.formatPrintUsage
import com.spoolbook.app.ui.components.formatSignedGrams
import com.spoolbook.app.ui.theme.BrandInk
import com.spoolbook.app.ui.theme.BrandLime
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun HistoryScreen(
    viewModel: InventoryViewModel,
    onOpenInventory: () -> Unit,
    onEditPrint: (String) -> Unit,
    onEditAdjustment: (String) -> Unit,
) {
    val snapshot by viewModel.inventory.collectAsState()
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var typeName by rememberSaveable { mutableStateOf<String?>(null) }
    var spoolId by rememberSaveable { mutableStateOf<String?>(null) }
    var fromIso by rememberSaveable { mutableStateOf<String?>(null) }
    var toIso by rememberSaveable { mutableStateOf<String?>(null) }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    var showSpoolPicker by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ActivityItem?>(null) }
    var working by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val current = snapshot ?: run {
        LoadingScreen()
        return
    }
    val activities = remember(current.prints, current.adjustments) {
        buildActivities(current.prints, current.adjustments)
    }
    val spoolsById = remember(current.spools) { current.spools.associateBy { it.id } }
    val sortedSpools = remember(current.spools) { current.spools.sortedBy { it.name.lowercase() } }
    val activityEffects = remember(current.prints, current.adjustments, current.spools) {
        val printsBySpool = current.prints.groupBy { it.spoolId }
        val adjustmentsBySpool = current.adjustments.groupBy { it.spoolId }
        current.spools.flatMap { spool ->
            buildLedger(spool, printsBySpool[spool.id].orEmpty(), adjustmentsBySpool[spool.id].orEmpty()).entries
        }.associate { "${it.activity.type}:${it.activity.id}" to it.effectG }
    }

    val selectedType = typeName?.let { runCatching { EntryType.valueOf(it) }.getOrNull() }
    val fromDate = fromIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val toDate = toIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val hasAdvancedFilters = spoolId != null || fromDate != null || toDate != null
    val isFiltered = query.isNotBlank() || selectedType != null || hasAdvancedFilters
    val dateRangeInvalid = fromDate != null && toDate != null && fromDate.isAfter(toDate)
    val filtered = remember(activities, query, selectedType, spoolId, fromDate, toDate) {
        filterHistory(activities, HistoryFilter(search = query, type = selectedType, spoolId = spoolId, fromDate = fromDate, toDate = toDate))
    }
    val selectedSpoolName = spoolId?.let { spoolsById[it]?.name ?: "Archived spool" }
    val advancedCount = listOfNotNull(spoolId, fromDate, toDate).size
    val otherFilterCount = listOfNotNull(selectedType, if (query.isNotBlank()) query else null).size

    fun clearAllFilters() {
        query = ""
        typeName = null
        spoolId = null
        fromIso = null
        toIso = null
        showFilters = false
    }
    val entryNoun = if (activities.size == 1) "entry" else "entries"
    val spoolNoun = if (current.spools.size == 1) "spool" else "spools"

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { ScreenTopBar(title = "History") },
        bottomBar = {
            SpoolbookBottomBar(
                selected = AppTab.HISTORY,
                onSelect = { if (it == AppTab.INVENTORY) onOpenInventory() },
            )
        },
    ) { inner ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(
                    text = "Every spool has a story.",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isFiltered) {
                        if (filtered.size == 1) {
                            "1 of ${activities.size} $entryNoun ${if (activities.size == 1) "matches" else "match"} your filters."
                        } else {
                            "${filtered.size} of ${activities.size} $entryNoun ${if (activities.size == 1) "matches" else "match"} your filters."
                        }
                    } else {
                        "${activities.size} $entryNoun across ${current.spools.size} $spoolNoun."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
            }
            if (feedback != null || errorMessage != null) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        feedback?.let { MessageBanner(it) }
                        errorMessage?.let { MessageBanner(it, isError = true) }
                    }
                }
            }
            if (activities.isNotEmpty()) {
                item {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Search history") },
                        placeholder = { Text("Project or reason") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        trailingIcon = if (query.isNotEmpty()) {
                            {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Outlined.Remove, contentDescription = "Clear search")
                                }
                            }
                        } else null,
                        shape = RoundedCornerShape(18.dp),
                    )
                }
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChipButton("All entries", selectedType == null) { typeName = null }
                        FilterChipButton("Prints", selectedType == EntryType.PRINT) {
                            typeName = if (selectedType == EntryType.PRINT) null else EntryType.PRINT.name
                        }
                        FilterChipButton("Adjustments", selectedType == EntryType.ADJUSTMENT) {
                            typeName = if (selectedType == EntryType.ADJUSTMENT) null else EntryType.ADJUSTMENT.name
                        }
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChipButton(
                            label = if (advancedCount > 0) "Spool & dates · $advancedCount" else "Spool & dates",
                            selected = showFilters || hasAdvancedFilters,
                            onClick = { showFilters = !showFilters },
                        )
                        if (isFiltered) {
                            TextButton(onClick = ::clearAllFilters) { Text("Clear filters") }
                        }
                    }
                }
                if (showFilters || hasAdvancedFilters) {
                    item {
                        SurfaceCard {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Outlined.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                                    Text("Narrow the timeline", style = MaterialTheme.typography.titleMedium)
                                }
                                PickerField(
                                    label = "Spool",
                                    value = selectedSpoolName.orEmpty(),
                                    placeholder = "All spools",
                                    onClick = { showSpoolPicker = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    leadingIcon = Icons.Outlined.History,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OptionalDatePickerField(
                                        label = "From",
                                        date = fromDate,
                                        onDateSelected = { fromIso = it.toString() },
                                        modifier = Modifier.weight(1f),
                                    )
                                    OptionalDatePickerField(
                                        label = "To",
                                        date = toDate,
                                        onDateSelected = { toIso = it.toString() },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (dateRangeInvalid) {
                                    Text(
                                        text = "The start date is after the end date.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                                if (fromDate != null || toDate != null) {
                                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                        TextButton(onClick = { fromIso = null; toIso = null }) {
                                            Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(17.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Any dates")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            when {
                activities.isEmpty() -> item {
                    EmptyState(
                        icon = Icons.Outlined.History,
                        title = "No history yet",
                        message = "Log a print or adjust a spool balance and it will show up here, newest first.",
                        actionLabel = "Back to inventory",
                        onAction = onOpenInventory,
                    )
                }
                filtered.isEmpty() -> item {
                    EmptyState(
                        icon = Icons.Outlined.Search,
                        title = "No matching entries",
                        message = "Try a different search, spool, date range, or entry type.",
                        actionLabel = "Clear filters",
                        onAction = ::clearAllFilters,
                    )
                }
                else -> items(filtered, key = { "${it.type}:${it.id}" }) { item ->
                    HistoryEntryCard(
                        item = item,
                        spoolName = spoolsById[item.spoolId]?.name,
                        effectG = activityEffects["${item.type}:${item.id}"] ?: 0.0,
                        enabled = !working,
                        onEdit = {
                            feedback = null
                            errorMessage = null
                            when (item.type) {
                                EntryType.PRINT -> onEditPrint(item.id)
                                EntryType.ADJUSTMENT -> onEditAdjustment(item.id)
                            }
                        },
                        onDelete = {
                            feedback = null
                            errorMessage = null
                            pendingDelete = item
                        },
                    )
                }
            }
        }
    }

    if (showSpoolPicker) {
        SpoolPickerDialog(
            title = "Filter by spool",
            spools = sortedSpools,
            selectedId = spoolId,
            onSelect = {
                spoolId = it.id
                showSpoolPicker = false
            },
            onDismiss = { showSpoolPicker = false },
        )
    }

    pendingDelete?.let { target ->
        val title = if (target.type == EntryType.PRINT) {
            "Delete this print?"
        } else {
            "Delete this adjustment?"
        }
        val titleText = if (target.type == EntryType.PRINT) {
            target.projectName ?: "Print entry"
        } else {
            target.reason ?: "Adjustment entry"
        }
        com.spoolbook.app.ui.components.ConfirmDialog(
            title = title,
            message = "\"$titleText\" will be removed from ${spoolsById[target.spoolId]?.name ?: "the spool"} and its balance will be recalculated.",
            confirmLabel = "Delete entry",
            destructive = true,
            onConfirm = {
                pendingDelete = null
                scope.launch {
                    working = true
                    val result = when (target.type) {
                        EntryType.PRINT -> viewModel.deletePrint(target.id)
                        EntryType.ADJUSTMENT -> viewModel.deleteAdjustment(target.id)
                    }
                    working = false
                    result.onSuccess {
                        feedback = if (target.type == EntryType.PRINT) "Print deleted." else "Adjustment deleted."
                    }.onFailure {
                        errorMessage = it.message ?: "Couldn't delete that entry."
                    }
                }
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

@Composable
private fun HistoryEntryCard(
    item: ActivityItem,
    spoolName: String?,
    effectG: Double,
    enabled: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val isPrint = item.type == EntryType.PRINT
    val title = if (isPrint) item.projectName.orEmpty() else item.reason.orEmpty()
    val detail = if (isPrint) {
        "${item.quantity ?: 0} × ${formatGramsCompact(item.gramsPerItem ?: 0.0)} per print"
    } else if (item.adjustmentKind == AdjustmentKind.SET) {
        "${adjustmentKindLabel(item.adjustmentKind)} to ${formatGramsCompact(item.amountG ?: 0.0)}"
    } else {
        adjustmentKindLabel(item.adjustmentKind)
    }
    SurfaceCard {
        Column(modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 6.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(36.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isPrint) Icons.Outlined.Print else Icons.Outlined.Tune,
                        contentDescription = null,
                        tint = if (isPrint) BrandInk else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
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
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (isPrint) formatPrintUsage(-effectG) else formatSignedGrams(effectG),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = when {
                        effectG > 0.0 -> MaterialTheme.colorScheme.primary
                        effectG < 0.0 -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "${formatDateTime(item.occurredAt)} · ${spoolName ?: "Unknown spool"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!item.notes.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = item.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onEdit, enabled = enabled, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Edit")
                }
                TextButton(onClick = onDelete, enabled = enabled, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(5.dp))
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
