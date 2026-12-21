package com.spoolbook.app.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.spoolbook.app.domain.FilamentMaterial
import com.spoolbook.app.ui.InventoryViewModel
import com.spoolbook.app.ui.components.ConfirmDialog
import com.spoolbook.app.ui.components.EmptyState
import com.spoolbook.app.ui.components.FilterChipButton
import com.spoolbook.app.ui.components.LoadingScreen
import com.spoolbook.app.ui.components.MessageBanner
import com.spoolbook.app.ui.components.OptionalDatePickerField
import com.spoolbook.app.ui.components.PrimaryActionButton
import com.spoolbook.app.ui.components.ScreenTopBar
import com.spoolbook.app.ui.components.SectionLabel
import com.spoolbook.app.ui.components.SpoolbookTextField
import com.spoolbook.app.ui.components.SurfaceCard
import com.spoolbook.app.ui.forms.SpoolDraft
import com.spoolbook.app.ui.forms.SpoolDraftSaver
import com.spoolbook.app.ui.forms.toDraft
import com.spoolbook.app.ui.forms.validate
import kotlinx.coroutines.launch

@Composable
fun SpoolFormScreen(
    viewModel: InventoryViewModel,
    spoolId: String?,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onDeleted: () -> Unit,
) {
    val snapshot by viewModel.inventory.collectAsState()
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var attemptedSave by remember { mutableStateOf(false) }
    var serverError by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val editing = spoolId != null

    val current = snapshot
    if (current == null) {
        LoadingScreen()
        return
    }
    val existing = spoolId?.let { id -> current.spools.firstOrNull { it.id == id } }
    if (editing && existing == null) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = { ScreenTopBar(title = "Edit spool", onBack = onBack) },
        ) { inner ->
            Box(modifier = Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = Icons.Outlined.Inventory2,
                    title = "Spool not found",
                    message = "It may have been deleted. Return to your inventory to pick another spool.",
                    actionLabel = "Go back",
                    onAction = onBack,
                )
            }
        }
        return
    }

    val initialDraft = remember(spoolId) { existing?.toDraft() ?: SpoolDraft() }
    var draft by rememberSaveable(spoolId, stateSaver = SpoolDraftSaver) { mutableStateOf(initialDraft) }
    val errors = draft.validate()
    val showErrors = attemptedSave
    val materialChoices: List<FilamentMaterial?> = listOf(null) + FilamentMaterial.entries

    fun submit() {
        attemptedSave = true
        serverError = null
        if (saving || errors.hasErrors) return
        scope.launch {
            saving = true
            val result = viewModel.saveSpool(draft, spoolId)
            saving = false
            result.onSuccess { onSaved() }.onFailure {
                serverError = it.message ?: "Couldn't save this spool. Please try again."
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { ScreenTopBar(title = if (editing) "Edit spool" else "New spool", onBack = { if (!saving) onBack() }) },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column(modifier = Modifier.navigationBarsPadding()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp)) {
                        PrimaryActionButton(
                            text = when {
                                saving -> "Saving…"
                                editing -> "Save changes"
                                else -> "Add spool"
                            },
                            onClick = ::submit,
                            modifier = Modifier.weight(1f),
                            enabled = !saving,
                            icon = if (editing) Icons.Outlined.Check else Icons.Outlined.Add,
                        )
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
            item {
                Text(
                    text = if (editing) "Tune the spool." else "Add a spool.",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = if (editing) {
                        "Update the label, starting weight, or purchase details. Your print and adjustment history stays intact."
                    } else {
                        "Give your filament a name and a starting weight. Spoolbook tracks what's left from there."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (serverError != null) {
                item { MessageBanner(serverError.orEmpty(), isError = true) }
            }
            if (showErrors && errors.hasErrors) {
                item { MessageBanner("A few details need your attention before this spool can be saved.", isError = true) }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("The basics")
                    SurfaceCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SpoolbookTextField(
                                value = draft.name,
                                onValueChange = { draft = draft.copy(name = it) },
                                label = "Spool name",
                                placeholder = "e.g. Galaxy Black PETG",
                                error = errors.name.takeIf { showErrors },
                                enabled = !saving,
                            )
                            SpoolbookTextField(
                                value = draft.initialWeightG,
                                onValueChange = { draft = draft.copy(initialWeightG = it) },
                                label = "Starting weight (g)",
                                placeholder = "1000",
                                error = errors.initialWeightG.takeIf { showErrors },
                                enabled = !saving,
                                keyboardType = KeyboardType.Decimal,
                            )
                            Text(
                                text = "Use the full weight of the filament when the spool was new, not the empty reel.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Material",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    materialChoices.forEach { material ->
                                        FilterChipButton(
                                            label = material?.label ?: "Unspecified",
                                            selected = draft.material == material,
                                            onClick = { if (!saving) draft = draft.copy(material = material) },
                                        )
                                    }
                                }
                            }
                            if (draft.material == FilamentMaterial.OTHER) {
                                SpoolbookTextField(
                                    value = draft.customMaterial,
                                    onValueChange = { draft = draft.copy(customMaterial = it) },
                                    label = "Custom material",
                                    placeholder = "e.g. Nylon, PC, Wood-fill",
                                    error = errors.customMaterial.takeIf { showErrors },
                                    enabled = !saving,
                                )
                            }
                            SpoolbookTextField(
                                value = draft.color,
                                onValueChange = { draft = draft.copy(color = it) },
                                label = "Color (optional)",
                                placeholder = "#2F7D5B",
                                error = errors.color.takeIf { showErrors },
                                enabled = !saving,
                            )
                            Text(
                                text = "A hex color adds a matching swatch to your shelf, e.g. #2F7D5B.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("Purchase · optional")
                    SurfaceCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SpoolbookTextField(
                                value = draft.brand,
                                onValueChange = { draft = draft.copy(brand = it) },
                                label = "Brand (optional)",
                                placeholder = "e.g. Prusament, eSun, Bambu Lab",
                                enabled = !saving,
                            )
                            OptionalDatePickerField(
                                label = "Purchase date (optional)",
                                date = draft.purchaseDate,
                                onDateSelected = { if (!saving) draft = draft.copy(purchaseDate = it) },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = "Not set",
                            )
                            if (draft.purchaseDate != null) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    TextButton(onClick = { if (!saving) draft = draft.copy(purchaseDate = null) }, enabled = !saving) {
                                        Text("Clear purchase date")
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                SpoolbookTextField(
                                    value = draft.purchasePrice,
                                    onValueChange = { draft = draft.copy(purchasePrice = it) },
                                    label = "Price (optional)",
                                    placeholder = "0.00",
                                    error = errors.purchasePrice.takeIf { showErrors },
                                    enabled = !saving,
                                    keyboardType = KeyboardType.Decimal,
                                    modifier = Modifier.weight(1f),
                                )
                                SpoolbookTextField(
                                    value = draft.purchaseCurrency,
                                    onValueChange = { draft = draft.copy(purchaseCurrency = it) },
                                    label = "Currency",
                                    placeholder = "HKD",
                                    enabled = !saving,
                                    modifier = Modifier.weight(0.7f),
                                )
                            }
                            Text(
                                text = "Add a price and Spoolbook can estimate the cost of each print.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("Notes")
                    SurfaceCard {
                        Column(modifier = Modifier.padding(16.dp)) {
                            SpoolbookTextField(
                                value = draft.notes,
                                onValueChange = { draft = draft.copy(notes = it) },
                                label = "Notes (optional)",
                                placeholder = "Storage spot, drying schedule, anything useful…",
                                singleLine = false,
                                minLines = 3,
                                enabled = !saving,
                            )
                        }
                    }
                }
            }
            if (editing && spoolId != null) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        OutlinedButton(
                            onClick = { showDeleteConfirm = true },
                            enabled = !saving,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                        ) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(19.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Delete this spool",
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Removes the spool and all of its history.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (showDeleteConfirm && spoolId != null && existing != null) {
        ConfirmDialog(
            title = "Delete this spool permanently?",
            message = "\"${existing.name}\" and all of its prints and adjustments will be removed from this device. This can't be undone.",
            confirmLabel = "Delete spool",
            destructive = true,
            onConfirm = {
                showDeleteConfirm = false
                scope.launch {
                    saving = true
                    val result = viewModel.deleteSpool(spoolId)
                    saving = false
                    result.onSuccess { onDeleted() }.onFailure {
                        serverError = it.message ?: "Couldn't delete this spool."
                    }
                }
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }
}
