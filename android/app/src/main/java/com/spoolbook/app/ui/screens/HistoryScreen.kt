package com.spoolbook.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.spoolbook.app.R
import com.spoolbook.app.domain.ActivityItem
import com.spoolbook.app.domain.AdjustmentKind
import com.spoolbook.app.domain.EntryType
import com.spoolbook.app.domain.HistoryFilter
import com.spoolbook.app.domain.filterHistory
import com.spoolbook.app.domain.formatGramsCompact
import com.spoolbook.app.ui.InventoryViewModel
import com.spoolbook.app.ui.components.AppTab
import com.spoolbook.app.ui.components.BrandTopBar
import com.spoolbook.app.ui.components.CompactFilterButton
import com.spoolbook.app.ui.components.CompactSearchField
import com.spoolbook.app.ui.components.ConfirmDialog
import com.spoolbook.app.ui.components.EmptyState
import com.spoolbook.app.ui.components.FilterChipButton
import com.spoolbook.app.ui.components.GlassSheetHandle
import com.spoolbook.app.ui.components.GlassSurface
import com.spoolbook.app.ui.components.LoadingScreen
import com.spoolbook.app.ui.components.MessageBanner
import com.spoolbook.app.ui.components.OptionalDatePickerField
import com.spoolbook.app.ui.components.PickerField
import com.spoolbook.app.ui.components.PrimaryActionButton
import com.spoolbook.app.ui.components.SpoolPickerDialog
import com.spoolbook.app.ui.components.SpoolbookBottomBar
import com.spoolbook.app.ui.components.SurfaceCard
import com.spoolbook.app.ui.components.adjustmentKindLabel
import com.spoolbook.app.ui.components.formatDateTime
import com.spoolbook.app.ui.components.formatPrintDetail
import com.spoolbook.app.ui.components.formatPrintUsage
import com.spoolbook.app.ui.components.formatSignedGrams
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    viewModel: InventoryViewModel,
    onOpenInventory: () -> Unit,
    onOpenData: () -> Unit,
    onEditPrint: (String) -> Unit,
    onEditAdjustment: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val snapshot by viewModel.inventory.collectAsState()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var query by rememberSaveable { mutableStateOf("") }
    var typeName by rememberSaveable { mutableStateOf<String?>(null) }
    var spoolId by rememberSaveable { mutableStateOf<String?>(null) }
    var fromIso by rememberSaveable { mutableStateOf<String?>(null) }
    var toIso by rememberSaveable { mutableStateOf<String?>(null) }
    var appliedTypeName by rememberSaveable { mutableStateOf<String?>(null) }
    var appliedSpoolId by rememberSaveable { mutableStateOf<String?>(null) }
    var appliedFromIso by rememberSaveable { mutableStateOf<String?>(null) }
    var appliedToIso by rememberSaveable { mutableStateOf<String?>(null) }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    var showSpoolPicker by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ActivityItem?>(null) }
    var working by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val current =
        snapshot ?: run {
            LoadingScreen()
            return
        }
    val activities = current.activitiesNewestFirst
    val spoolsById = current.spoolsById
    val sortedSpools = current.spoolsByName
    val activityEffects = current.activityEffects

    val selectedType = appliedTypeName?.let { runCatching { EntryType.valueOf(it) }.getOrNull() }
    val fromDate = appliedFromIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val toDate = appliedToIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val filterCount = listOfNotNull(selectedType, appliedSpoolId, fromDate, toDate).size
    val isFiltered = query.isNotBlank() || filterCount > 0
    val filtered =
        remember(activities, query, selectedType, appliedSpoolId, fromDate, toDate) {
            filterHistory(
                activities,
                HistoryFilter(search = query, type = selectedType, spoolId = appliedSpoolId, fromDate = fromDate, toDate = toDate),
            )
        }
    val draftType = typeName?.let { runCatching { EntryType.valueOf(it) }.getOrNull() }
    val draftFromDate = fromIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val draftToDate = toIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val dateRangeInvalid = draftFromDate != null && draftToDate != null && draftFromDate.isAfter(draftToDate)
    val draftSpoolName = spoolId?.let { spoolsById[it]?.name ?: stringResource(R.string.unavailable_spool) }
    val hasDraftFilters = typeName != null || spoolId != null || fromIso != null || toIso != null

    fun clearAllFilters() {
        query = ""
        typeName = null
        spoolId = null
        fromIso = null
        toIso = null
        appliedTypeName = null
        appliedSpoolId = null
        appliedFromIso = null
        appliedToIso = null
    }

    fun discardDraftFilters() {
        typeName = appliedTypeName
        spoolId = appliedSpoolId
        fromIso = appliedFromIso
        toIso = appliedToIso
    }

    fun clearDraftFilters() {
        typeName = null
        spoolId = null
        fromIso = null
        toIso = null
    }

    fun applyFilters() {
        if (dateRangeInvalid) return
        appliedTypeName = typeName
        appliedSpoolId = spoolId
        appliedFromIso = fromIso
        appliedToIso = toIso
        showFilters = false
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = { BrandTopBar(onOpenSettings = onOpenSettings) },
            snackbarHost = { SnackbarHost(snackbarHostState, Modifier.padding(bottom = 72.dp)) },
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
                        stringResource(R.string.tab_history),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CompactSearchField(
                                value = query,
                                onValueChange = { query = it },
                                placeholder = stringResource(R.string.search_activity),
                                modifier = Modifier.weight(1f),
                            )
                            CompactFilterButton(
                                activeCount = filterCount,
                                onClick = {
                                    discardDraftFilters()
                                    showFilters = true
                                },
                            )
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                if (isFiltered) {
                                    stringResource(R.string.showing_results, filtered.size, activities.size)
                                } else {
                                    pluralStringResource(R.plurals.entry_count, activities.size, activities.size)
                                },
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (isFiltered) {
                                TextButton(onClick = ::clearAllFilters) {
                                    Text(stringResource(R.string.clear_filters), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
                when {
                    activities.isEmpty() ->
                        item {
                            EmptyState(
                                icon = Icons.Outlined.History,
                                title = stringResource(R.string.no_activity_title),
                                message = stringResource(R.string.no_activity_message),
                                actionLabel = stringResource(R.string.back_to_inventory),
                                onAction = onOpenInventory,
                            )
                        }
                    filtered.isEmpty() ->
                        item {
                            EmptyState(
                                icon = Icons.Outlined.Search,
                                title = stringResource(R.string.no_matching_activity),
                                message = stringResource(R.string.try_another_search),
                                actionLabel = stringResource(R.string.clear_filters),
                                onAction = ::clearAllFilters,
                            )
                        }
                    else ->
                        items(filtered, key = { "${it.type}:${it.id}" }) { item ->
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
        SpoolbookBottomBar(
            selected = AppTab.HISTORY,
            onSelect = {
                when (it) {
                    AppTab.INVENTORY -> onOpenInventory()
                    AppTab.HISTORY -> Unit
                    AppTab.DATA -> onOpenData()
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    if (showFilters) {
        ModalBottomSheet(
            onDismissRequest = {
                discardDraftFilters()
                showFilters = false
            },
            containerColor = Color.Transparent,
            tonalElevation = 0.dp,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = {},
        ) {
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    GlassSheetHandle()
                    Text(
                        stringResource(R.string.filters),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        stringResource(R.string.type),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChipButton(stringResource(R.string.all_entries), draftType == null) { typeName = null }
                        FilterChipButton(stringResource(R.string.prints), draftType == EntryType.PRINT) {
                            typeName = if (draftType == EntryType.PRINT) null else EntryType.PRINT.name
                        }
                        FilterChipButton(stringResource(R.string.adjustments), draftType == EntryType.ADJUSTMENT) {
                            typeName = if (draftType == EntryType.ADJUSTMENT) null else EntryType.ADJUSTMENT.name
                        }
                    }
                    PickerField(
                        label = stringResource(R.string.spool),
                        value = draftSpoolName.orEmpty(),
                        placeholder = stringResource(R.string.all_spools),
                        onClick = { showSpoolPicker = true },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OptionalDatePickerField(
                            label = stringResource(R.string.from_date),
                            date = draftFromDate,
                            onDateSelected = { fromIso = it.toString() },
                            modifier = Modifier.weight(1f),
                        )
                        OptionalDatePickerField(
                            label = stringResource(R.string.to_date),
                            date = draftToDate,
                            onDateSelected = { toIso = it.toString() },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (dateRangeInvalid) {
                        Text(
                            text = stringResource(R.string.date_range_error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    if (fromIso != null || toIso != null) {
                        TextButton(onClick = {
                            fromIso = null
                            toIso = null
                        }) {
                            Text(stringResource(R.string.any_dates))
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (hasDraftFilters) {
                            TextButton(onClick = ::clearDraftFilters) { Text(stringResource(R.string.clear)) }
                        }
                        PrimaryActionButton(
                            text = stringResource(R.string.done),
                            onClick = ::applyFilters,
                            modifier = Modifier.weight(1f),
                            enabled = !dateRangeInvalid,
                        )
                    }
                }
            }
        }
    }

    if (showSpoolPicker) {
        SpoolPickerDialog(
            title = stringResource(R.string.filter_by_spool),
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
        val titleText =
            if (target.type == EntryType.PRINT) {
                target.projectName ?: stringResource(R.string.print_entry)
            } else {
                target.reason ?: stringResource(R.string.adjustment_entry)
            }
        val deletedMessage = stringResource(R.string.entry_deleted)
        val deleteFailedMessage = stringResource(R.string.delete_entry_failed)
        ConfirmDialog(
            title = stringResource(R.string.delete_entry_title),
            message =
                stringResource(
                    R.string.delete_entry_message,
                    titleText,
                    spoolsById[target.spoolId]?.name ?: stringResource(R.string.spool),
                ),
            confirmLabel = stringResource(R.string.delete),
            destructive = true,
            onConfirm = {
                pendingDelete = null
                scope.launch {
                    working = true
                    val result = viewModel.deleteHistoryEntry(target)
                    working = false
                    result
                        .onSuccess {
                            feedback = deletedMessage
                            snackbarHostState.showSnackbar(deletedMessage)
                        }.onFailure {
                            val message = it.message ?: deleteFailedMessage
                            errorMessage = message
                            snackbarHostState.showSnackbar(message)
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
    val colors = MaterialTheme.colorScheme
    var menuOpen by remember { mutableStateOf(false) }
    val isPrint = item.type == EntryType.PRINT
    val title = if (isPrint) item.projectName.orEmpty() else item.reason.orEmpty()
    val detail =
        if (isPrint) {
            formatPrintDetail(item.quantity ?: 0, item.gramsPerItem ?: 0.0)
        } else if (item.adjustmentKind == AdjustmentKind.SET) {
            "${adjustmentKindLabel(item.adjustmentKind)} to ${formatGramsCompact(item.amountG ?: 0.0)}"
        } else {
            adjustmentKindLabel(item.adjustmentKind)
        }
    SurfaceCard {
        Column(modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)) {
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
                        tint = if (isPrint) colors.primary else colors.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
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
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isPrint) formatPrintUsage(-effectG) else formatSignedGrams(effectG),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (effectG > 0.0) colors.secondary else colors.onSurface,
                )
                Box {
                    IconButton(onClick = { menuOpen = true }, enabled = enabled) {
                        Icon(
                            Icons.Outlined.MoreVert,
                            contentDescription = stringResource(R.string.entry_actions),
                            modifier = Modifier.size(19.dp),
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
            Spacer(Modifier.height(7.dp))
            Text(
                text = "${formatDateTime(item.occurredAt)} · ${spoolName ?: stringResource(R.string.unknown_spool)}",
                modifier = Modifier.padding(start = 43.dp, end = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            if (!item.notes.isNullOrBlank()) {
                Spacer(Modifier.height(5.dp))
                Text(
                    text = item.notes,
                    modifier = Modifier.padding(start = 43.dp, end = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
