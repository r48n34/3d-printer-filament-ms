package com.spoolbook.app.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SettingsBackupRestore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spoolbook.app.domain.FilamentFilter
import com.spoolbook.app.domain.FilamentMaterial
import com.spoolbook.app.domain.InventorySummary
import com.spoolbook.app.domain.SpoolStatusFilter
import com.spoolbook.app.domain.StockStatus
import com.spoolbook.app.domain.activeSpools
import com.spoolbook.app.domain.filterSpools
import com.spoolbook.app.domain.formatGramsCompact
import com.spoolbook.app.domain.progressPercent
import com.spoolbook.app.domain.stockStatus
import com.spoolbook.app.domain.summarizeInventory
import com.spoolbook.app.ui.InventoryViewModel
import com.spoolbook.app.ui.QuickPrintCard
import com.spoolbook.app.ui.components.AppTab
import com.spoolbook.app.ui.components.EmptyState
import com.spoolbook.app.ui.components.FilterChipButton
import com.spoolbook.app.ui.components.LoadingScreen
import com.spoolbook.app.ui.components.SpoolCard
import com.spoolbook.app.ui.components.SpoolbookBottomBar
import com.spoolbook.app.ui.components.WeightProgress
import com.spoolbook.app.ui.components.ledgersBySpool
import com.spoolbook.app.ui.theme.BrandInk
import com.spoolbook.app.ui.theme.BrandLime

private enum class ShelfFilter(val label: String) {
    ON_SHELF("On shelf"),
    IN_STOCK("In stock"),
    RUNNING_LOW("Running low"),
    BELOW_ZERO("Below zero"),
    ARCHIVED("Archived"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: InventoryViewModel,
    onOpenSpool: (String) -> Unit,
    onAddSpool: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenBackup: () -> Unit,
) {
    val snapshot by viewModel.inventory.collectAsState()
    val current = snapshot
    if (current == null) {
        LoadingScreen()
        return
    }
    val ledgers = remember(current) { current.ledgersBySpool() }
    val active = remember(current.spools) { activeSpools(current.spools) }
    val summary = remember(current.spools, ledgers) { summarizeInventory(current.spools, ledgers) }

    var query by rememberSaveable { mutableStateOf("") }
    var materialName by rememberSaveable { mutableStateOf<String?>(null) }
    var shelfFilterName by rememberSaveable { mutableStateOf(ShelfFilter.ON_SHELF.name) }
    val shelfFilter = ShelfFilter.valueOf(shelfFilterName)
    val material = materialName?.let { name -> FilamentMaterial.entries.firstOrNull { it.name == name } }

    val filtered = remember(current.spools, ledgers, query, materialName, shelfFilterName) {
        val candidates = if (shelfFilter == ShelfFilter.ARCHIVED) current.spools else active
        filterSpools(
            candidates,
            FilamentFilter(
                search = query,
                material = material,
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
    val isFiltered = query.isNotBlank() || materialName != null || shelfFilter != ShelfFilter.ON_SHELF
    fun clearFilters() {
        query = ""
        materialName = null
        shelfFilterName = ShelfFilter.ON_SHELF.name
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            SpoolbookBottomBar(
                selected = AppTab.INVENTORY,
                onSelect = { tab -> if (tab == AppTab.HISTORY) onOpenHistory() },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(innerPadding)
                .clipToBounds(),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "home_header") {
                HomeHeader(onOpenBackup = onOpenBackup)
            }
            item(key = "inventory_hero") {
                InventoryHero(
                    summary = summary,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
            if (active.isNotEmpty()) {
                item(key = "quick_print") {
                    QuickPrintCard(
                        activeSpools = active,
                        ledgerById = ledgers,
                        viewModel = viewModel,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
            }
            item(key = "shelf_header") {
                Column(
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Your spools",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                if (isFiltered) "${filtered.size} shown" else "${filtered.size} ${if (filtered.size == 1) "spool" else "spools"}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Button(
                            onClick = onAddSpool,
                            modifier = Modifier.height(46.dp),
                            shape = RoundedCornerShape(6.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add spool", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            item(key = "shelf_search") {
                ShelfSearchField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
            item(key = "material_filters") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChipButton(
                        label = "All materials",
                        selected = materialName == null,
                        onClick = { materialName = null },
                    )
                    FilamentMaterial.entries.forEach { option ->
                        FilterChipButton(
                            label = option.label,
                            selected = material == option,
                            onClick = { materialName = option.name },
                        )
                    }
                }
            }
            item(key = "status_filters") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ShelfFilter.entries.forEach { option ->
                        FilterChipButton(
                            label = option.label,
                            selected = shelfFilter == option,
                            onClick = { shelfFilterName = option.name },
                        )
                    }
                }
            }
            if (filtered.isEmpty()) {
                item(key = "empty_shelf") {
                    if (isFiltered) {
                        EmptyState(
                            icon = Icons.Outlined.Search,
                            title = "Nothing on this shelf",
                            message = "No spools match your search and filters. Try a different combination.",
                            actionLabel = "Clear filters",
                            onAction = { clearFilters() },
                        )
                    } else {
                        EmptyState(
                            icon = Icons.Outlined.Inventory2,
                            title = if (current.spools.isEmpty()) "Your shelf is empty" else "Every spool is archived",
                            message = if (current.spools.isEmpty()) {
                                "Add your first filament spool to track every gram, print and top-up."
                            } else {
                                "Add a new spool or switch to the Archived filter to revisit your history."
                            },
                            actionLabel = if (current.spools.isEmpty()) "Add your first spool" else "Add a new spool",
                            onAction = onAddSpool,
                        )
                    }
                }
            } else {
                items(filtered, key = { it.id }) { spool ->
                    val ledger = ledgers[spool.id]
                    SpoolCard(
                        spool = spool,
                        remainingG = ledger?.balanceG ?: spool.initialWeightG,
                        totalPrintedG = ledger?.totalPrintedG ?: 0.0,
                        estimatedCost = ledger?.estimatedCost,
                        printCount = ledger?.printCount ?: 0,
                        modifier = Modifier.padding(horizontal = 20.dp),
                        onClick = { onOpenSpool(spool.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeHeader(onOpenBackup: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(BrandInk, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Inventory2, contentDescription = null, tint = BrandLime, modifier = Modifier.size(23.dp))
            }
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Spoolbook",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    "Filament, accounted for.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Surface(
                onClick = onOpenBackup,
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.SettingsBackupRestore, contentDescription = "Backup and restore", modifier = Modifier.size(22.dp))
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            "Know what's on your shelf.",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
            lineHeight = 39.sp,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Track every spool, print and top-up. Works offline.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun InventoryHero(summary: InventorySummary, modifier: Modifier = Modifier) {
    val heroShape = RoundedCornerShape(30.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(heroShape)
            .background(BrandInk),
    ) {
        Column(modifier = Modifier.padding(horizontal = 22.dp, vertical = 21.dp)) {
            Text(
                "Filament on hand",
                style = MaterialTheme.typography.titleMedium,
                color = BrandLime,
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    formatGramsCompact(summary.totalRemainingG),
                    style = MaterialTheme.typography.displayMedium,
                    color = Color.White,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "remaining",
                    modifier = Modifier.padding(bottom = 7.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.66f),
                )
            }
            Spacer(Modifier.height(12.dp))
            WeightProgress(
                fraction = (summary.stockPercent / 100.0).toFloat(),
                color = BrandLime,
                trackColor = Color.White.copy(alpha = 0.14f),
                height = 8.dp,
            )
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${progressPercent(summary.totalStartingG, summary.totalRemainingG).toInt().coerceIn(0, 100)}% of starting stock left",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.66f),
                )
                Text(
                    "${summary.activeCount} active",
                    style = MaterialTheme.typography.labelMedium,
                    color = BrandLime,
                )
            }
            Spacer(Modifier.height(17.dp))
            Text(
                "Started with ${formatGramsCompact(summary.totalStartingG)}  ·  ${summary.archivedCount} archived",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.62f),
            )
        }
    }
}

@Composable
private fun ShelfSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text("Search name, brand or material") },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingIcon = if (value.isNotEmpty()) {
            {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                }
            }
        } else null,
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    )
}
