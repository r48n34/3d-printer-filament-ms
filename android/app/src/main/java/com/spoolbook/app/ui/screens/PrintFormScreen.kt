package com.spoolbook.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.spoolbook.app.R
import com.spoolbook.app.domain.InventoryConflictException
import com.spoolbook.app.domain.PrintRecord
import com.spoolbook.app.domain.estimatedCost
import com.spoolbook.app.domain.formatGramsCompact
import com.spoolbook.app.domain.formatMoney
import com.spoolbook.app.domain.printTotalG
import com.spoolbook.app.domain.projectBalance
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
import com.spoolbook.app.ui.forms.PrintDraft
import com.spoolbook.app.ui.forms.PrintDraftSaver
import com.spoolbook.app.ui.forms.localDateTimeToInstant
import com.spoolbook.app.ui.forms.nowDraft
import com.spoolbook.app.ui.forms.parseDecimalInput
import com.spoolbook.app.ui.forms.parseWholeNumberInput
import com.spoolbook.app.ui.forms.toDraft
import com.spoolbook.app.ui.forms.validate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.util.UUID

@Composable
fun PrintFormScreen(
    viewModel: InventoryViewModel,
    printId: String?,
    initialSpoolId: String?,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val snapshot by viewModel.inventory.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val saveFailure = stringResource(R.string.save_print_failed)
    var saving by remember { mutableStateOf(false) }
    var attemptedSave by remember { mutableStateOf(false) }
    var serverError by remember { mutableStateOf<String?>(null) }
    var conflict by remember { mutableStateOf(false) }
    var showSpoolPicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    val editing = printId != null

    val current = snapshot
    if (current == null) {
        LoadingScreen()
        return
    }
    val existing = printId?.let { id -> current.prints.firstOrNull { it.id == id } }
    if (editing && existing == null) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = { ScreenTopBar(title = stringResource(R.string.edit_print), onBack = onBack) },
        ) { inner ->
            Box(modifier = Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = Icons.Outlined.History,
                    title = stringResource(R.string.print_not_found),
                    message = stringResource(R.string.print_not_found_message),
                    actionLabel = stringResource(R.string.go_back),
                    onAction = onBack,
                )
            }
        }
        return
    }

    val firstActiveSpoolId =
        remember(current.spools) {
            current.spoolsByName.firstOrNull { it.archivedAt == null }?.id
        }
    val initialDraft =
        remember(printId, firstActiveSpoolId) {
            if (existing != null) {
                existing.toDraft()
            } else {
                val (date, hour, minute) = nowDraft()
                PrintDraft(
                    spoolId = (initialSpoolId ?: firstActiveSpoolId).orEmpty(),
                    date = date,
                    hour = hour,
                    minute = minute,
                    recordId = UUID.randomUUID().toString(),
                    createdAt = Instant.now(),
                )
            }
        }
    var draft by rememberSaveable(printId, stateSaver = PrintDraftSaver) { mutableStateOf(initialDraft) }
    var baselineDraft by rememberSaveable(printId, stateSaver = PrintDraftSaver) { mutableStateOf(initialDraft) }
    val errors = draft.validate()
    val showErrors = attemptedSave
    val dirty = draft != baselineDraft
    val remainingById = current.remainingBySpoolId
    val selectableSpools =
        remember(current.spools, existing?.spoolId) {
            current.spoolsByName.filter { it.archivedAt == null || it.id == existing?.spoolId }
        }

    val selectedSpool = current.spoolsById[draft.spoolId]
    val quantity = parseWholeNumberInput(draft.quantity)?.takeIf { it > 0 }
    val gramsPerItem = parseDecimalInput(draft.gramsPerItem)?.takeIf { it > 0.0 }
    val previewTotal = if (quantity != null && gramsPerItem != null) printTotalG(quantity, gramsPerItem) else null
    val previewCost =
        if (previewTotal != null && selectedSpool != null) {
            estimatedCost(selectedSpool.purchasePrice, selectedSpool.initialWeightG, previewTotal)
        } else {
            null
        }
    val previewCostLabel =
        previewCost?.let { formatMoney(it, selectedSpool?.purchaseCurrency) }
            ?: if (previewTotal != null && selectedSpool != null) stringResource(R.string.not_priced) else "—"
    val projectedBalance by
        produceState<Double?>(
            initialValue = null,
            current,
            quantity,
            gramsPerItem,
            selectedSpool?.id,
            draft.date,
            draft.hour,
            draft.minute,
            draft.createdAt,
            existing?.id,
        ) {
            value =
                if (quantity == null || gramsPerItem == null || selectedSpool == null) {
                    null
                } else {
                    val spool = selectedSpool
                    val previewQuantity = quantity
                    val previewGrams = gramsPerItem
                    withContext(Dispatchers.Default) {
                        val now = Instant.now()
                        val previewRecord =
                            PrintRecord(
                                id = existing?.id ?: draft.recordId.ifBlank { "preview" },
                                spoolId = spool.id,
                                projectName = draft.projectName.ifBlank { "Preview" },
                                quantity = previewQuantity,
                                gramsPerItem = previewGrams,
                                printedAt = localDateTimeToInstant(draft.date, draft.hour, draft.minute, original = existing?.printedAt),
                                createdAt = existing?.createdAt ?: draft.createdAt ?: now,
                                updatedAt = now,
                            )
                        projectBalance(
                            spool = spool,
                            existingPrints = current.prints,
                            existingAdjustments = current.adjustments,
                            replacedPrintId = existing?.id,
                            candidatePrint = previewRecord,
                        )
                    }
                }
        }
    val projected = projectedBalance
    val targetArchived = selectedSpool?.archivedAt != null

    fun reloadLatest() {
        val latest = printId?.let { id -> current.prints.firstOrNull { it.id == id } } ?: return
        val fresh = latest.toDraft()
        draft = fresh
        baselineDraft = fresh
        attemptedSave = false
        conflict = false
        serverError = null
    }

    fun submit() {
        attemptedSave = true
        serverError = null
        conflict = false
        if (saving || errors.hasErrors) return
        saving = true
        scope.launch {
            val result = viewModel.savePrint(draft, printId)
            saving = false
            result.onSuccess { onSaved() }.onFailure {
                serverError = it.message ?: saveFailure
                conflict = it is InventoryConflictException
            }
        }
    }

    fun requestBack() {
        when {
            saving -> Unit
            dirty -> showDiscardConfirm = true
            else -> onBack()
        }
    }
    BackHandler(enabled = saving || dirty) { requestBack() }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            ScreenTopBar(
                title = if (editing) stringResource(R.string.edit_print) else stringResource(R.string.log_print),
                onBack = ::requestBack,
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column(modifier = Modifier.navigationBarsPadding()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp)) {
                        PrimaryActionButton(
                            text =
                                when {
                                    saving -> stringResource(R.string.saving)
                                    editing -> stringResource(R.string.save_changes)
                                    else -> stringResource(R.string.log_print)
                                },
                            onClick = ::submit,
                            modifier = Modifier.weight(1f),
                            enabled = !saving,
                            icon = if (editing) Icons.Outlined.Check else Icons.Outlined.Print,
                        )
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
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (serverError != null) {
                item { MessageBanner(serverError.orEmpty(), isError = true) }
            }
            if (conflict && editing && existing != null) {
                item {
                    TextButton(onClick = ::reloadLatest) {
                        Text(stringResource(R.string.reload_latest))
                    }
                }
            }
            if (showErrors && errors.hasErrors) {
                item { MessageBanner(stringResource(R.string.check_fields), isError = true) }
            }
            if (!editing && selectableSpools.isEmpty()) {
                item {
                    MessageBanner(
                        stringResource(R.string.no_active_spools_print_error),
                        isError = true,
                    )
                }
            }
            if (targetArchived) {
                item {
                    MessageBanner(
                        stringResource(R.string.archived_spool_print_warning),
                    )
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel(stringResource(R.string.print_details))
                    SurfaceCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            PickerField(
                                label = stringResource(R.string.spool),
                                value =
                                    selectedSpool?.name
                                        ?: if (draft.spoolId.isNotBlank()) stringResource(R.string.unavailable_spool) else "",
                                placeholder = stringResource(R.string.choose_filament_spool),
                                onClick = { showSpoolPicker = true },
                                enabled = !saving,
                                error = errors.spoolId.takeIf { showErrors },
                                leadingIcon = Icons.Outlined.Inventory2,
                            )
                            SpoolbookTextField(
                                value = draft.projectName,
                                onValueChange = { draft = draft.copy(projectName = it) },
                                label = stringResource(R.string.project_name),
                                placeholder = stringResource(R.string.placeholder_project_name),
                                error = errors.projectName.takeIf { showErrors },
                                enabled = !saving,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                SpoolbookTextField(
                                    value = draft.quantity,
                                    onValueChange = { draft = draft.copy(quantity = it) },
                                    label = stringResource(R.string.quantity),
                                    placeholder = "1",
                                    error = errors.quantity.takeIf { showErrors },
                                    enabled = !saving,
                                    keyboardType = KeyboardType.Number,
                                    modifier = Modifier.weight(0.8f),
                                )
                                SpoolbookTextField(
                                    value = draft.gramsPerItem,
                                    onValueChange = { draft = draft.copy(gramsPerItem = it) },
                                    label = stringResource(R.string.grams_per_item),
                                    placeholder = stringResource(R.string.placeholder_grams_per_item),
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
                SurfaceCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.summary),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    stringResource(R.string.total_used),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = previewTotal?.let(::formatGramsCompact) ?: "—",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    stringResource(R.string.estimated_cost),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = previewCostLabel,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(12.dp))
                        if (projected != null) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = stringResource(R.string.remaining_after),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = formatGramsCompact(projected),
                                    style = MaterialTheme.typography.titleMedium,
                                    color =
                                        if (projected <
                                            0.0
                                        ) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                )
                            }
                            if (projected < 0.0) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = stringResource(R.string.print_below_zero_warning),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        } else {
                            Text(
                                text = stringResource(R.string.print_preview_prompt),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel(stringResource(R.string.notes))
                    SurfaceCard {
                        Column(modifier = Modifier.padding(16.dp)) {
                            SpoolbookTextField(
                                value = draft.notes,
                                onValueChange = { draft = draft.copy(notes = it) },
                                label = stringResource(R.string.notes_optional),
                                placeholder = stringResource(R.string.placeholder_notes_print),
                                singleLine = false,
                                minLines = 3,
                                enabled = !saving,
                            )
                        }
                    }
                }
            }
            if (printId != null) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        OutlinedButton(
                            onClick = { showDeleteConfirm = true },
                            enabled = !saving,
                            shape = RoundedCornerShape(8.dp),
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
                                stringResource(R.string.delete_this_print),
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSpoolPicker) {
        SpoolPickerDialog(
            title = stringResource(R.string.choose_spool),
            spools = selectableSpools,
            selectedId = draft.spoolId.takeIf { it.isNotBlank() },
            remainingById = remainingById,
            onSelect = {
                draft = draft.copy(spoolId = it.id)
                showSpoolPicker = false
            },
            onDismiss = { showSpoolPicker = false },
            emptyMessage = stringResource(R.string.no_active_spools_picker_empty),
        )
    }

    if (showDeleteConfirm && printId != null) {
        val deleteFailure = stringResource(R.string.delete_print_failed)
        val unavailableMessage = stringResource(R.string.print_unavailable)
        ConfirmDialog(
            title = stringResource(R.string.delete_print_title),
            message = stringResource(R.string.delete_print_message),
            confirmLabel = stringResource(R.string.delete_print_confirm),
            destructive = true,
            onConfirm = {
                showDeleteConfirm = false
                saving = true
                scope.launch {
                    val result =
                        existing?.let {
                            viewModel.deletePrintRecord(it, expectedRevision = requireNotNull(draft.baseRevision))
                        }
                            ?: Result.failure(IllegalStateException(unavailableMessage))
                    saving = false
                    result.onSuccess { onSaved() }.onFailure {
                        serverError = it.message ?: deleteFailure
                        conflict = it is InventoryConflictException
                    }
                }
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }

    if (showDiscardConfirm) {
        ConfirmDialog(
            title = stringResource(R.string.discard_title),
            message = stringResource(R.string.discard_print_message),
            confirmLabel = stringResource(R.string.discard),
            destructive = true,
            onConfirm = {
                showDiscardConfirm = false
                onBack()
            },
            onDismiss = { showDiscardConfirm = false },
        )
    }
}
