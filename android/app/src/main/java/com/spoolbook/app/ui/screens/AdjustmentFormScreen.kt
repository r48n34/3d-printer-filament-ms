package com.spoolbook.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.spoolbook.app.domain.AdjustmentKind
import com.spoolbook.app.domain.AdjustmentRecord
import com.spoolbook.app.domain.formatGramsCompact
import com.spoolbook.app.domain.parseHexColor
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
import com.spoolbook.app.ui.forms.AdjustmentDraft
import com.spoolbook.app.ui.forms.AdjustmentDraftSaver
import com.spoolbook.app.ui.forms.amountLabel
import com.spoolbook.app.ui.forms.kindLabel
import com.spoolbook.app.ui.forms.nowDraft
import com.spoolbook.app.ui.forms.parseDecimalInput
import com.spoolbook.app.ui.forms.toDraft
import com.spoolbook.app.ui.forms.validate
import com.spoolbook.app.ui.theme.BrandInk
import com.spoolbook.app.ui.theme.BrandLime
import kotlinx.coroutines.launch
import java.time.Instant

private val AdjustmentHeroMuted = Color(0xFFB9C9BD)

@Composable
fun AdjustmentFormScreen(
    viewModel: InventoryViewModel,
    adjustmentId: String?,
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
    val editing = adjustmentId != null

    val current = snapshot
    if (current == null) {
        LoadingScreen()
        return
    }
    val existing = adjustmentId?.let { id -> current.adjustments.firstOrNull { it.id == id } }
    if (editing && existing == null) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = { ScreenTopBar(title = "Edit adjustment", onBack = onBack) },
        ) { inner ->
            Box(modifier = Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = Icons.Outlined.History,
                    title = "Adjustment not found",
                    message = "This entry may have been deleted. Go back to see your latest history.",
                    actionLabel = "Go back",
                    onAction = onBack,
                )
            }
        }
        return
    }

    val initialDraft = remember(adjustmentId) {
        if (existing != null) {
            existing.toDraft()
        } else {
            val (date, hour, minute) = nowDraft()
            AdjustmentDraft(
                spoolId = initialSpoolId.orEmpty(),
                kind = AdjustmentKind.REMOVE,
                date = date,
                hour = hour,
                minute = minute,
            )
        }
    }
    var draft by rememberSaveable(adjustmentId, stateSaver = AdjustmentDraftSaver) { mutableStateOf(initialDraft) }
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
    val parsedAmount = parseDecimalInput(draft.amountG)
    val amountValid = parsedAmount != null && (draft.kind == AdjustmentKind.SET && parsedAmount >= 0.0 || draft.kind != AdjustmentKind.SET && parsedAmount > 0.0)
    val currentBalance = ledgers[draft.spoolId]?.balanceG
    val projectedBalance = if (selectedSpool != null && parsedAmount != null && amountValid) {
        val now = Instant.now()
        val previewRecord = AdjustmentRecord(
            id = existing?.id ?: "preview",
            spoolId = selectedSpool.id,
            kind = draft.kind,
            amountG = parsedAmount,
            reason = draft.reason.ifBlank { "Preview" },
            adjustedAt = now,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
        )
        projectBalance(
            spool = selectedSpool,
            existingPrints = current.prints,
            existingAdjustments = current.adjustments,
            candidateId = existing?.id,
            candidateAdjustment = previewRecord,
        )
    } else null
    val delta = if (projectedBalance != null && currentBalance != null) {
        roundTo(projectedBalance - currentBalance, 2)
    } else null
    val targetArchived = selectedSpool?.archivedAt != null
    val accent = parseHexColor(selectedSpool?.color)?.let { Color(it) }

    fun submit() {
        attemptedSave = true
        serverError = null
        if (saving || errors.hasErrors) return
        scope.launch {
            saving = true
            val result = viewModel.saveAdjustment(draft, adjustmentId)
            saving = false
            result.onSuccess { onSaved() }.onFailure {
                serverError = it.message ?: "Couldn't save this adjustment. Please try again."
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { ScreenTopBar(title = if (editing) "Edit adjustment" else "Adjust filament", onBack = { if (!saving) onBack() }) },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column(modifier = Modifier.navigationBarsPadding()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp)) {
                        PrimaryActionButton(
                            text = when {
                                saving -> "Saving…"
                                editing -> "Save changes"
                                else -> "Save adjustment"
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
                    text = if (editing) "Update this adjustment." else "Correct the spool balance.",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = "Log filament added, removed or wasted outside a print, or set the actual remaining weight.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (serverError != null) {
                item { MessageBanner(serverError.orEmpty(), isError = true) }
            }
            if (showErrors && errors.hasErrors) {
                item { MessageBanner("Check the highlighted fields before saving this adjustment.", isError = true) }
            }
            if (!editing && selectableSpools.isEmpty()) {
                item {
                    MessageBanner(
                        "No active spools are available. Add or restore a spool before adjusting it.",
                        isError = true,
                    )
                }
            }
            if (targetArchived) {
                item {
                    MessageBanner(
                        "This spool is archived. You can update its existing entry, but restore the spool before adding a new adjustment.",
                    )
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("The spool")
                    SurfaceCard {
                        Column(modifier = Modifier.padding(16.dp)) {
                            PickerField(
                                label = "Spool",
                                value = selectedSpool?.name ?: if (draft.spoolId.isNotBlank()) "Unavailable spool" else "",
                                placeholder = "Choose a filament spool",
                                onClick = { showSpoolPicker = true },
                                enabled = !saving,
                                error = errors.spoolId.takeIf { showErrors },
                                leadingIcon = Icons.Outlined.Inventory2,
                            )
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("What happened?")
                    SurfaceCard {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            AdjustmentKind.entries.forEach { kind ->
                                val selected = draft.kind == kind
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp)
                                        .selectable(
                                            selected = selected,
                                            enabled = !saving,
                                            role = Role.RadioButton,
                                            onClick = { draft = draft.copy(kind = kind) },
                                        ),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(
                                        selected = selected,
                                        onClick = null,
                                        enabled = !saving,
                                    )
                                    Column(modifier = Modifier.weight(1f).padding(top = 8.dp, bottom = 8.dp, end = 12.dp)) {
                                        Text(
                                            text = kindLabel(kind),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = when (kind) {
                                                AdjustmentKind.ADD -> "Filament returned, reweighed higher, or added outside a print."
                                                AdjustmentKind.REMOVE -> "Waste, purges, snags, or filament used without a print record."
                                                AdjustmentKind.SET -> "Count what's physically left and correct the tracked balance."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("The amount")
                    SurfaceCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SpoolbookTextField(
                                value = draft.amountG,
                                onValueChange = { draft = draft.copy(amountG = it) },
                                label = amountLabel(draft.kind),
                                placeholder = if (draft.kind == AdjustmentKind.SET) "e.g. 420" else "e.g. 25",
                                error = errors.amountG.takeIf { showErrors },
                                enabled = !saving,
                                keyboardType = KeyboardType.Decimal,
                            )
                            SpoolbookTextField(
                                value = draft.reason,
                                onValueChange = { draft = draft.copy(reason = it) },
                                label = "Reason",
                                placeholder = when (draft.kind) {
                                    AdjustmentKind.ADD -> "e.g. Returned unused filament"
                                    AdjustmentKind.REMOVE -> "e.g. Nozzle purge and failed test"
                                    AdjustmentKind.SET -> "e.g. Monthly shelf count"
                                },
                                error = errors.reason.takeIf { showErrors },
                                enabled = !saving,
                            )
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
                        text = "Balance preview",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color(0xFFFBFCF8),
                    )
                    Spacer(Modifier.height(12.dp))
                    if (projectedBalance != null) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (editing) "Balance after editing" else "Balance after saving",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AdjustmentHeroMuted,
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = formatGramsCompact(projectedBalance),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = if (projectedBalance < 0.0) Color(0xFFFFB4A8) else Color(0xFFFBFCF8),
                                )
                            }
                            if (currentBalance != null && delta != null) {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Current balance", style = MaterialTheme.typography.bodySmall, color = AdjustmentHeroMuted)
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = formatGramsCompact(currentBalance),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = AdjustmentHeroMuted,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
                        Spacer(Modifier.height(12.dp))
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(accent ?: BrandLime),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = selectedSpool?.name.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFFBFCF8),
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            if (delta != null) {
                                val effect = when (draft.kind) {
                                    AdjustmentKind.ADD -> "adds ${formatGramsCompact(delta)}"
                                    AdjustmentKind.REMOVE -> if (delta <= 0.0) "removes ${formatGramsCompact(-delta)}" else "adds ${formatGramsCompact(delta)}"
                                    AdjustmentKind.SET -> when {
                                        delta > 0.0 -> "adds ${formatGramsCompact(delta)}"
                                        delta < 0.0 -> "removes ${formatGramsCompact(-delta)}"
                                        else -> "no change"
                                    }
                                }
                                Text(effect, style = MaterialTheme.typography.bodySmall, color = BrandLime, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        if (projectedBalance < 0.0) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "This adjustment leaves the spool below zero. You can still save it, and we'll flag the negative balance on your shelf.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFFFC9BF),
                            )
                        }
                    } else {
                        Text(
                            text = if (draft.kind == AdjustmentKind.SET) {
                                "Choose a spool and enter its actual remaining weight to preview the corrected balance."
                            } else {
                                "Choose a spool and enter an amount greater than zero to preview the new balance."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = AdjustmentHeroMuted,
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
                                placeholder = "Anything worth remembering about this adjustment…",
                                singleLine = false,
                                minLines = 3,
                                enabled = !saving,
                            )
                        }
                    }
                }
            }
            if (editing && adjustmentId != null) {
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
                            Text("Delete this adjustment", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Deleting it removes its effect from the spool balance.",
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

    if (showDeleteConfirm && adjustmentId != null) {
        ConfirmDialog(
            title = "Delete this adjustment?",
            message = "The entry will be removed from history and its effect will be taken out of the spool balance. This can't be undone.",
            confirmLabel = "Delete adjustment",
            destructive = true,
            onConfirm = {
                showDeleteConfirm = false
                scope.launch {
                    saving = true
                    val result = viewModel.deleteAdjustment(adjustmentId)
                    saving = false
                    result.onSuccess { onSaved() }.onFailure {
                        serverError = it.message ?: "Couldn't delete this adjustment."
                    }
                }
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }
}
