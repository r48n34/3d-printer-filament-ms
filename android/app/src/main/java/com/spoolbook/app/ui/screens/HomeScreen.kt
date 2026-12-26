package com.spoolbook.app.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.spoolbook.app.R
import com.spoolbook.app.domain.FilamentFilter
import com.spoolbook.app.domain.FilamentMaterial
import com.spoolbook.app.domain.SpoolStatusFilter
import com.spoolbook.app.domain.StockStatus
import com.spoolbook.app.domain.activeSpools
import com.spoolbook.app.domain.filterSpools
import com.spoolbook.app.domain.stockStatus
import com.spoolbook.app.ui.InventoryViewModel
import com.spoolbook.app.ui.components.AppTab
import com.spoolbook.app.ui.components.BrandTopBar
import com.spoolbook.app.ui.components.CompactFilterButton
import com.spoolbook.app.ui.components.CompactSearchField
import com.spoolbook.app.ui.components.EmptyState
import com.spoolbook.app.ui.components.FilterChipButton
import com.spoolbook.app.ui.components.GlassIconActionButton
import com.spoolbook.app.ui.components.GlassSheetHandle
import com.spoolbook.app.ui.components.GlassSurface
import com.spoolbook.app.ui.components.LoadingScreen
import com.spoolbook.app.ui.components.OptionPickerDialog
import com.spoolbook.app.ui.components.PickerField
import com.spoolbook.app.ui.components.PrimaryActionButton
import com.spoolbook.app.ui.components.SpoolCard
import com.spoolbook.app.ui.components.SpoolbookBottomBar

private enum class ShelfFilter(
    @StringRes val labelRes: Int,
) {
    ON_SHELF(R.string.status_on_shelf),
    IN_STOCK(R.string.status_in_stock),
    RUNNING_LOW(R.string.status_running_low),
    BELOW_ZERO(R.string.status_below_zero),
    ARCHIVED(R.string.status_archived),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: InventoryViewModel,
    onOpenSpool: (String) -> Unit,
    onAddSpool: () -> Unit,
    onLogPrint: () -> Unit,
    onOpenAms: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenAnalysis: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val snapshot by viewModel.inventory.collectAsStateWithLifecycle()
    val current = snapshot
    if (current == null) {
        LoadingScreen()
        return
    }
    val ledgers = current.ledgers
    val active = remember(current.spools) { activeSpools(current.spools) }

    var query by rememberSaveable { mutableStateOf("") }
    var materialName by rememberSaveable { mutableStateOf<String?>(null) }
    var labelFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var shelfFilterName by rememberSaveable { mutableStateOf(ShelfFilter.ON_SHELF.name) }
    var appliedMaterialName by rememberSaveable { mutableStateOf<String?>(null) }
    var appliedLabelFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var appliedShelfFilterName by rememberSaveable { mutableStateOf(ShelfFilter.ON_SHELF.name) }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    var showMaterialPicker by remember { mutableStateOf(false) }
    var showLabelPicker by remember { mutableStateOf(false) }
    val shelfFilter = ShelfFilter.valueOf(appliedShelfFilterName)
    val material = appliedMaterialName?.let { name -> FilamentMaterial.entries.firstOrNull { it.name == name } }
    val draftMaterial = materialName?.let { name -> FilamentMaterial.entries.firstOrNull { it.name == name } }
    val draftShelfFilter = ShelfFilter.valueOf(shelfFilterName)

    val filtered =
        remember(current.spools, ledgers, query, appliedMaterialName, appliedLabelFilter, appliedShelfFilterName) {
            val candidates = if (shelfFilter == ShelfFilter.ARCHIVED) current.spools else active
            filterSpools(
                candidates,
                FilamentFilter(
                    search = query,
                    material = material,
                    label = appliedLabelFilter,
                    status = if (shelfFilter == ShelfFilter.ARCHIVED) SpoolStatusFilter.ARCHIVED else SpoolStatusFilter.ACTIVE,
                ),
            ).filter { spool ->
                val status = spool.stockStatus(ledgers[spool.id]?.balanceG ?: spool.initialWeightG)
                when (shelfFilter) {
                    ShelfFilter.ON_SHELF -> true
                    ShelfFilter.IN_STOCK -> status == StockStatus.IN_STOCK
                    ShelfFilter.RUNNING_LOW -> status == StockStatus.RUNNING_LOW
                    ShelfFilter.BELOW_ZERO -> status == StockStatus.BELOW_ZERO
                    ShelfFilter.ARCHIVED -> true
                }
            }
        }
    val activeFilterCount =
        (if (shelfFilter != ShelfFilter.ON_SHELF) 1 else 0) +
            (if (appliedMaterialName != null) 1 else 0) +
            (if (appliedLabelFilter != null) 1 else 0)
    val isFiltered = query.isNotBlank() || activeFilterCount > 0
    val hasDraftFilters = draftShelfFilter != ShelfFilter.ON_SHELF || materialName != null || labelFilter != null

    fun clearFilters() {
        query = ""
        materialName = null
        labelFilter = null
        shelfFilterName = ShelfFilter.ON_SHELF.name
        appliedMaterialName = null
        appliedLabelFilter = null
        appliedShelfFilterName = ShelfFilter.ON_SHELF.name
    }

    fun discardDraftFilters() {
        materialName = appliedMaterialName
        labelFilter = appliedLabelFilter
        shelfFilterName = appliedShelfFilterName
    }

    fun clearDraftFilters() {
        materialName = null
        labelFilter = null
        shelfFilterName = ShelfFilter.ON_SHELF.name
    }

    fun applyFilters() {
        appliedMaterialName = materialName
        appliedLabelFilter = labelFilter
        appliedShelfFilterName = shelfFilterName
        showFilters = false
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = { BrandTopBar() },
        ) { innerPadding ->
            LazyColumn(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (current.spools.isNotEmpty()) {
                    item(key = "home_controls") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CompactSearchField(
                                value = query,
                                onValueChange = { query = it },
                                placeholder = stringResource(R.string.search_filaments),
                                modifier = Modifier.weight(1f),
                            )
                            CompactFilterButton(
                                activeCount = activeFilterCount,
                                onClick = {
                                    discardDraftFilters()
                                    showFilters = true
                                },
                            )
                            GlassIconActionButton(
                                icon = Icons.Outlined.Add,
                                label = stringResource(R.string.add_spool),
                                onClick = onAddSpool,
                            )
                            if (active.isNotEmpty()) {
                                GlassIconActionButton(
                                    icon = Icons.Outlined.Print,
                                    label = stringResource(R.string.log_print),
                                    onClick = onLogPrint,
                                    primary = true,
                                )
                            }
                        }
                    }
                    item(key = "shelf_count") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                pluralStringResource(R.plurals.spool_count, filtered.size, filtered.size),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (isFiltered) {
                                TextButton(onClick = ::clearFilters) {
                                    Text(stringResource(R.string.clear_filters), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
                if (filtered.isEmpty()) {
                    item(key = "empty_shelf") {
                        val noSpools = current.spools.isEmpty()
                        val activeShelfEmpty =
                            !noSpools &&
                                active.isEmpty() &&
                                shelfFilter == ShelfFilter.ON_SHELF &&
                                query.isBlank() &&
                                appliedMaterialName == null &&
                                appliedLabelFilter == null
                        EmptyState(
                            icon = if (isFiltered && !activeShelfEmpty) Icons.Outlined.Search else Icons.Outlined.Inventory2,
                            title =
                                when {
                                    noSpools -> stringResource(R.string.no_spools_title)
                                    activeShelfEmpty -> stringResource(R.string.no_active_spools_title)
                                    else -> stringResource(R.string.no_matching_spools_title)
                                },
                            message =
                                when {
                                    noSpools -> stringResource(R.string.no_spools_message)
                                    activeShelfEmpty -> stringResource(R.string.no_active_spools_message)
                                    else -> stringResource(R.string.try_another_search)
                                },
                            actionLabel =
                                when {
                                    noSpools -> stringResource(R.string.add_spool)
                                    activeShelfEmpty -> stringResource(R.string.view_archived)
                                    isFiltered -> stringResource(R.string.clear_filters)
                                    else -> null
                                },
                            onAction =
                                when {
                                    noSpools -> onAddSpool
                                    activeShelfEmpty -> (
                                        {
                                            shelfFilterName = ShelfFilter.ARCHIVED.name
                                            appliedShelfFilterName = ShelfFilter.ARCHIVED.name
                                        }
                                    )
                                    isFiltered -> ::clearFilters
                                    else -> null
                                },
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { spool ->
                        SpoolCard(
                            spool = spool,
                            remainingG = ledgers[spool.id]?.balanceG ?: spool.initialWeightG,
                            onClick = { onOpenSpool(spool.id) },
                        )
                    }
                }
            }
        }
        SpoolbookBottomBar(
            selected = AppTab.INVENTORY,
            onSelect = { tab ->
                when (tab) {
                    AppTab.INVENTORY -> Unit
                    AppTab.AMS -> onOpenAms()
                    AppTab.HISTORY -> onOpenHistory()
                    AppTab.ANALYSIS -> onOpenAnalysis()
                    AppTab.SETTINGS -> onOpenSettings()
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
                        stringResource(R.string.status),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ShelfFilter.entries.forEach { option ->
                            FilterChipButton(
                                label = stringResource(option.labelRes),
                                selected = draftShelfFilter == option,
                                onClick = { shelfFilterName = option.name },
                            )
                        }
                    }
                    PickerField(
                        label = stringResource(R.string.material),
                        value =
                            when (draftMaterial) {
                                null -> ""
                                FilamentMaterial.OTHER -> stringResource(R.string.other_material)
                                else -> draftMaterial.label
                            },
                        placeholder = stringResource(R.string.all_materials),
                        onClick = { showMaterialPicker = true },
                    )
                    PickerField(
                        label = stringResource(R.string.labels),
                        value = labelFilter.orEmpty(),
                        placeholder = stringResource(R.string.all_labels),
                        onClick = { showLabelPicker = true },
                    )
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
                        )
                    }
                }
            }
        }
    }

    if (showMaterialPicker) {
        val allLabel = stringResource(R.string.all_materials)
        val otherLabel = stringResource(R.string.other_material)
        val options =
            remember(allLabel, otherLabel) {
                listOf("" to allLabel) +
                    FilamentMaterial.entries.map { option ->
                        option.name to if (option == FilamentMaterial.OTHER) otherLabel else option.label
                    }
            }
        OptionPickerDialog(
            title = stringResource(R.string.material),
            options = options,
            selectedValue = materialName.orEmpty(),
            onSelect = { selected ->
                materialName = selected.takeIf { it.isNotEmpty() }
                showMaterialPicker = false
            },
            onDismiss = { showMaterialPicker = false },
        )
    }

    if (showLabelPicker) {
        val allLabelsText = stringResource(R.string.all_labels)
        val labelOptions =
            remember(allLabelsText, current.uniqueLabels) {
                listOf("" to allLabelsText) + current.uniqueLabels.map { it to it }
            }
        OptionPickerDialog(
            title = stringResource(R.string.labels),
            options = labelOptions,
            selectedValue = labelFilter.orEmpty(),
            onSelect = { selected ->
                labelFilter = selected.takeIf { it.isNotEmpty() }
                showLabelPicker = false
            },
            onDismiss = { showLabelPicker = false },
        )
    }
}
