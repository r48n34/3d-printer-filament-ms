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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.spoolbook.app.domain.PrintRecord
import com.spoolbook.app.domain.formatGramsCompact
import com.spoolbook.app.domain.formatMoney
import com.spoolbook.app.domain.printTotalG
import com.spoolbook.app.domain.projectBalance
import com.spoolbook.app.domain.roundTo
import com.spoolbook.app.ui.InventoryViewModel
import com.spoolbook.app.ui.components.ConfirmDialog
import com.spoolbook.app.ui.components.DateTimeFields
import com.spoolbook.app.ui.components.EmptyState
import com.spoolbook.app.ui.components.LoadingScreen
import com.spoolbook.app.ui.components.MessageBanner
import com.spoolbook.app.ui.components.PickerField
import com.spoolbook.app.ui.components.PrimaryActionButton
import com.spoolbook.app.ui.components.ScreenTopBar
import com.spoolbook.app.ui.components.SectionLabel
import com.spoolbook.app.ui.components.SpoolPickerDialog
import com.spoolbook.app.ui.components.SpoolbookTextField
import com.spoolbook.app.ui.components.SurfaceCard
import com.spoolbook.app.ui.components.ledgersBySpool
import com.spoolbook.app.ui.forms.PrintDraft
import com.spoolbook.app.ui.forms.PrintDraftSaver
import com.spoolbook.app.ui.forms.nowDraft
import com.spoolbook.app.ui.forms.parseDecimalInput
import com.spoolbook.app.ui.forms.parseWholeNumberInput
import com.spoolbook.app.ui.forms.toDraft
import com.spoolbook.app.ui.forms.validate
import com.spoolbook.app.ui.theme.BrandInk
import com.spoolbook.app.ui.theme.BrandLime
import kotlinx.coroutines.launch
import java.time.Instant

private val PrintHeroMuted = Color(0xFFB9C9BD)

@Composable
fun PrintFormScreen(
    viewModel: InventoryViewModel,
    printId: String?,
    initialSpoolId: String?,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val snapshot by viewModel.inventory.collectAsState()
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var attemptedSave by remember { mutableStateOf(false) }
    var serverError by remember { mutableStateOf<String?>(null) }
    var showSpoolPicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val editing = printId != null

    val current = snapshot
    if (current == null) {
        LoadingScreen()
        return
    }
    val existing = printId?.let { id -> current.prints.firstOrNull { it.id == id } }
    if (editing && existing == null) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = { ScreenTopBar(title = "Edit print", onBack = onBack) },
        ) { inner ->
            Box(modifier = Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = Icons.Outlined.History,
                    title = "Print not found",
                    message = "This print entry may have been deleted. Go back to see your latest history.",
                    actionLabel = "Go back",
                    onAction = onBack,
                )
            }
        }
        return
    }

    val initialDraft = remember(printId) {
        if (existing != null) {
            existing.toDraft()
        } else {
            val (date, hour, minute) = nowDraft()
            PrintDraft(
                spoolId = initialSpoolId.orEmpty(),
                date = date,
                hour = hour,
                minute = minute,
            )
        }
    }
    var draft by rememberSaveable(printId, stateSaver = PrintDraftSaver) { mutableStateOf(initialDraft) }
    val errors = draft.validate()
    val showErrors = attemptedSave
    val ledgers = remember(current.spools, current.prints, current.adjustments) { current.ledgersBySpool() }
    val remainingById = remember(ledgers) { ledgers.mapValues { it.value.balanceG } }
    val selectableSpools = remember(current.spools, existing?.spoolId) {
        current.spools
            .filter { it.archivedAt == null || it.id == existing?.spoolId }
            .sortedBy { it.name.lowercase() }
    }

    val selectedSpool = current.spools.firstOrNull { it.id == draft.spoolId }
    val quantity = parseWholeNumberInput(draft.quantity)?.takeIf { it > 0 }
    val gramsPerItem = parseDecimalInput(draft.gramsPerItem)?.takeIf { it > 0.0 }
    val hasValidNumbers = quantity != null && gramsPerItem != null
    val previewTotal = if (hasValidNumbers) printTotalG(quantity!!, gramsPerItem!!) else null
    val estimatedCost = if (previewTotal != null && selectedSpool?.purchasePrice != null && selectedSpool.initialWeightG > 0.0) {
        roundTo(selectedSpool.purchasePrice * previewTotal / selectedSpool.initialWeightG, 4)
    } else null
    val previewCostLabel = estimatedCost?.let { formatMoney(it, selectedSpool?.purchaseCurrency) }
        ?: if (previewTotal != null && selectedSpool != null) "Not priced" else "—"
    val projectedBalance = if (previewTotal != null && quantity != null && gramsPerItem != null && selectedSpool != null) {
        val now = Instant.now()
        val previewRecord = PrintRecord(
            id = existing?.id ?: "preview",
            spoolId = selectedSpool.id,
            projectName = draft.projectName.ifBlank { "Preview" },
            quantity = quantity,
            gramsPerItem = gramsPerItem,
            printedAt = now,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
        )
        projectBalance(
            spool = selectedSpool,
            existingPrints = current.prints,
            existingAdjustments = current.adjustments,
            candidateId = existing?.id,
            candidatePrint = previewRecord,
        )
    } else null
    val targetArchived = selectedSpool?.archivedAt != null

    fun submit() {
        attemptedSave = true
        serverError = null
        if (saving || errors.hasErrors) return
        scope.launch {
            saving = true
            val result = viewModel.savePrint(draft, printId)
            saving = false
            result.onSuccess { onSaved() }.onFailure {
                serverError = it.message ?: "Couldn't save this print. Please try again."
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { ScreenTopBar(title = if (editing) "Edit print" else "Log print", onBack = { if (!saving) onBack() }) },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column(modifier = Modifier.navigationBarsPadding()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp)) {
                        PrimaryActionButton(
                            text = when {
                                saving -> "Saving…"
                                editing -> "Save changes"
                                else -> "Log print"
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
                    text = if (editing) "Update this print." else "What came off the bed?",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = if (editing) {
                        "Changing the spool, quantity, or weight recalculates both spools' balances automatically."
                    } else {
                        "Pick a spool, describe the project, and enter how much filament it used."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (serverError != null) {
                item { MessageBanner(serverError.orEmpty(), isError = true) }
            }
            if (showErrors && errors.hasErrors) {
                item { MessageBanner("Check the highlighted fields before saving this print.", isError = true) }
            }
            if (!editing && selectableSpools.isEmpty()) {
                item {
                    MessageBanner(
                        "No active spools are available. Add or restore a spool before logging a print.",
                        isError = true,
                    )
                }
            }
            if (targetArchived) {
                item {
                    MessageBanner(
                        "This spool is archived. You can update its existing entry, but restore the spool before logging a new print to it.",
                    )
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("The print")
                    SurfaceCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            PickerField(
                                label = "Spool",
                                value = selectedSpool?.name ?: if (draft.spoolId.isNotBlank()) "Unavailable spool" else "",
                                placeholder = "Choose a filament spool",
                                onClick = { showSpoolPicker = true },
                                enabled = !saving,
                                error = errors.spoolId.takeIf { showErrors },
                                leadingIcon = Icons.Outlined.Inventory2,
                            )
                            SpoolbookTextField(
                                value = draft.projectName,
                                onValueChange = { draft = draft.copy(projectName = it) },
                                label = "Project name",
                                placeholder = "e.g. Desk cable clips",
                                error = errors.projectName.takeIf { showErrors },
                                enabled = !saving,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                SpoolbookTextField(
                                    value = draft.quantity,
                                    onValueChange = { draft = draft.copy(quantity = it) },
                                    label = "Quantity",
                                    placeholder = "1",
                                    error = errors.quantity.takeIf { showErrors },
                                    enabled = !saving,
                                    keyboardType = KeyboardType.Number,
                                    modifier = Modifier.weight(0.8f),
                                )
                                SpoolbookTextField(
                                    value = draft.gramsPerItem,
                                    onValueChange = { draft = draft.copy(gramsPerItem = it) },
                                    label = "Grams per item",
                                    placeholder = "e.g. 42.5",
                                    error = errors.gramsPerItem.takeIf { showErrors },
                                    enabled = !saving,
                                    keyboardType = KeyboardType.Decimal,
                                    modifier = Modifier.weight(1.2f),
                                )
                            }
                            DateTimeFields(
                                date = draft.date,
                                hour = draft.hour,
                                minute = draft.minute,
                                onDateSelected = { if (!saving) draft = draft.copy(date = it) },
                                onTimeSelected = { hour, minute ->
                                    if (!saving) draft = draft.copy(hour = hour, minute = minute)
                                },
                            )
                        }
                    }
                }
            }
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(BrandInk)
                        .padding(18.dp),
                ) {
                    Text(
                        text = "Print preview",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color(0xFFFBFCF8),
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Total filament", style = MaterialTheme.typography.bodySmall, color = PrintHeroMuted)
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = previewTotal?.let(::formatGramsCompact) ?: "—",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color(0xFFFBFCF8),
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Estimated cost", style = MaterialTheme.typography.bodySmall, color = PrintHeroMuted)
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = previewCostLabel,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color(0xFFFBFCF8),
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
                    Spacer(Modifier.height(12.dp))
                    if (projectedBalance != null) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Balance after this print",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PrintHeroMuted,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = formatGramsCompact(projectedBalance),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (projectedBalance < 0.0) Color(0xFFFFB4A8) else BrandLime,
                            )
                        }
                        if (projectedBalance < 0.0) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "This print takes the spool below zero. You can still log it, and we'll flag the negative balance on your shelf.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFFFC9BF),
                            )
                        }
                    } else {
                        Text(
                            text = "Choose a spool and enter a quantity and weight per item to preview usage, cost, and remaining stock.",
                            style = MaterialTheme.typography.bodySmall,
                            color = PrintHeroMuted,
                        )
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
                                placeholder = "Failed supports, settings, or anything worth remembering…",
                                singleLine = false,
                                minLines = 3,
                                enabled = !saving,
                            )
                        }
                    }
                }
            }
            if (editing && printId != null) {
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
                            Text("Delete this print", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "The filament used will be added back to the spool.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (showSpoolPicker) {
        SpoolPickerDialog(
            title = "Choose a spool",
            spools = selectableSpools,
            selectedId = draft.spoolId.takeIf { it.isNotBlank() },
            remainingById = remainingById,
            onSelect = {
                draft = draft.copy(spoolId = it.id)
                showSpoolPicker = false
            },
            onDismiss = { showSpoolPicker = false },
            emptyMessage = "No active spools are available. Add or restore a spool first.",
        )
    }

    if (showDeleteConfirm && printId != null) {
        ConfirmDialog(
            title = "Delete this print?",
            message = "The entry will be removed from history and its filament will be added back to the spool. This can't be undone.",
            confirmLabel = "Delete print",
            destructive = true,
            onConfirm = {
                showDeleteConfirm = false
                scope.launch {
                    saving = true
                    val result = viewModel.deletePrint(printId)
                    saving = false
                    result.onSuccess { onSaved() }.onFailure {
                        serverError = it.message ?: "Couldn't delete this print."
                    }
                }
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }
}
