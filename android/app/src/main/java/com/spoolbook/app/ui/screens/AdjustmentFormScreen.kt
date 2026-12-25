package com.spoolbook.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.spoolbook.app.R
import com.spoolbook.app.domain.AdjustmentKind
import com.spoolbook.app.domain.AdjustmentRecord
import com.spoolbook.app.domain.InventoryConflictException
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
import com.spoolbook.app.ui.components.amountLabel
import com.spoolbook.app.ui.components.kindLabel
import com.spoolbook.app.ui.forms.AdjustmentDraft
import com.spoolbook.app.ui.forms.AdjustmentDraftSaver
import com.spoolbook.app.ui.forms.localDateTimeToInstant
import com.spoolbook.app.ui.forms.nowDraft
import com.spoolbook.app.ui.forms.parseDecimalInput
import com.spoolbook.app.ui.forms.toDraft
import com.spoolbook.app.ui.forms.validate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.util.UUID

@Composable
fun AdjustmentFormScreen(
    viewModel: InventoryViewModel,
    adjustmentId: String?,
    initialSpoolId: String?,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val snapshot by viewModel.inventory.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val saveFailure = stringResource(R.string.save_adjustment_failed)
    var saving by remember { mutableStateOf(false) }
    var attemptedSave by remember { mutableStateOf(false) }
    var serverError by remember { mutableStateOf<String?>(null) }
    var conflict by remember { mutableStateOf(false) }
    var showSpoolPicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    val editing = adjustmentId != null

    val current = snapshot
    if (current == null) {
        LoadingScreen()
        return
    }
    val existing = adjustmentId?.let { id -> current.adjustments.firstOrNull { it.id == id } }
    if (editing && existing == null) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = { ScreenTopBar(title = stringResource(R.string.edit_adjustment), onBack = onBack) },
        ) { inner ->
            Box(modifier = Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = Icons.Outlined.History,
                    title = stringResource(R.string.adjustment_not_found),
                    message = stringResource(R.string.adjustment_not_found_message),
                    actionLabel = stringResource(R.string.go_back),
                    onAction = onBack,
                )
            }
        }
        return
    }

    val initialDraft =
        remember(adjustmentId) {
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
                    recordId = UUID.randomUUID().toString(),
                    createdAt = Instant.now(),
                )
            }
        }
    var draft by rememberSaveable(adjustmentId, stateSaver = AdjustmentDraftSaver) { mutableStateOf(initialDraft) }
    var baselineDraft by rememberSaveable(adjustmentId, stateSaver = AdjustmentDraftSaver) { mutableStateOf(initialDraft) }
    val errors = draft.validate()
    val showErrors = attemptedSave
    val dirty = draft != baselineDraft
    val remainingById = current.remainingBySpoolId
    val selectableSpools =
        remember(current.spools, existing?.spoolId) {
            current.spoolsByName.filter { it.archivedAt == null || it.id == existing?.spoolId }
        }
    val selectedSpool = current.spoolsById[draft.spoolId]
    val parsedAmount = parseDecimalInput(draft.amountG)
    val amountValid =
        parsedAmount != null &&
            (draft.kind == AdjustmentKind.SET && parsedAmount >= 0.0 || draft.kind != AdjustmentKind.SET && parsedAmount > 0.0)
    val currentBalance = current.remainingBySpoolId[draft.spoolId]
    val projectedBalance by
        produceState<Double?>(
            initialValue = null,
            current,
            selectedSpool?.id,
            parsedAmount,
            draft.kind,
            draft.date,
            draft.hour,
            draft.minute,
            draft.createdAt,
            existing?.id,
        ) {
            value =
                if (selectedSpool == null || parsedAmount == null || !amountValid) {
                    null
                } else {
                    val spool = selectedSpool
                    val amount = parsedAmount
                    val kind = draft.kind
                    withContext(Dispatchers.Default) {
                        val now = Instant.now()
                        val previewRecord =
                            AdjustmentRecord(
                                id = existing?.id ?: draft.recordId.ifBlank { "preview" },
                                spoolId = spool.id,
                                kind = kind,
                                amountG = amount,
                                reason = draft.reason.ifBlank { "Preview" },
                                adjustedAt = localDateTimeToInstant(draft.date, draft.hour, draft.minute, original = existing?.adjustedAt),
                                createdAt = existing?.createdAt ?: draft.createdAt ?: now,
                                updatedAt = now,
                            )
                        projectBalance(
                            spool = spool,
                            existingPrints = current.prints,
                            existingAdjustments = current.adjustments,
                            replacedAdjustmentId = existing?.id,
                            candidateAdjustment = previewRecord,
                        )
                    }
                }
        }
    val projected = projectedBalance
    val delta =
        if (projected != null && currentBalance != null) {
            roundTo(projected - currentBalance, 2)
        } else {
            null
        }
    val targetArchived = selectedSpool?.archivedAt != null
    val accent = parseHexColor(selectedSpool?.color)?.let { Color(it) }

    fun reloadLatest() {
        val latest = adjustmentId?.let { id -> current.adjustments.firstOrNull { it.id == id } } ?: return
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
            val result = viewModel.saveAdjustment(draft, adjustmentId)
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
                title = if (editing) stringResource(R.string.edit_adjustment) else stringResource(R.string.adjust_stock),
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
                                stringResource(
                                    when {
                                        saving -> R.string.saving
                                        editing -> R.string.save_changes
                                        else -> R.string.save_adjustment
                                    },
                                ),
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
                        stringResource(R.string.no_active_spools_adjust_error),
                        isError = true,
                    )
                }
            }
            if (targetArchived) {
                item {
                    MessageBanner(
                        stringResource(R.string.archived_spool_adjust_warning),
                    )
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel(stringResource(R.string.spool))
                    SurfaceCard {
                        Column(modifier = Modifier.padding(16.dp)) {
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
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel(stringResource(R.string.adjustment))
                    SurfaceCard {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            AdjustmentKind.entries.forEach { kind ->
                                val selected = draft.kind == kind
                                Row(
                                    modifier =
                                        Modifier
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
                                    Spacer(Modifier.width(4.dp))
                                    Column(modifier = Modifier.weight(1f).padding(top = 12.dp, bottom = 12.dp, end = 12.dp)) {
                                        Text(
                                            text = kindLabel(kind),
                                            style = MaterialTheme.typography.titleMedium,
                                            color =
                                                if (selected) {
                                                    MaterialTheme.colorScheme.onSurface
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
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
                    SectionLabel(stringResource(R.string.balance_change))
                    SurfaceCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SpoolbookTextField(
                                value = draft.amountG,
                                onValueChange = { draft = draft.copy(amountG = it) },
                                label = amountLabel(draft.kind),
                                placeholder =
                                    stringResource(
                                        if (draft.kind == AdjustmentKind.SET) {
                                            R.string.placeholder_amount_set
                                        } else {
                                            R.string.placeholder_amount_delta
                                        },
                                    ),
                                error = errors.amountG.takeIf { showErrors },
                                enabled = !saving,
                                keyboardType = KeyboardType.Decimal,
                            )
                            SpoolbookTextField(
                                value = draft.reason,
                                onValueChange = { draft = draft.copy(reason = it) },
                                label = stringResource(R.string.reason),
                                placeholder =
                                    stringResource(
                                        when (draft.kind) {
                                            AdjustmentKind.ADD -> R.string.placeholder_reason_add
                                            AdjustmentKind.REMOVE -> R.string.placeholder_reason_remove
                                            AdjustmentKind.SET -> R.string.placeholder_reason_set
                                        },
                                    ),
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
                SurfaceCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.summary),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(12.dp))
                        if (projected != null) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        stringResource(R.string.remaining_after),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = formatGramsCompact(projected),
                                        style = MaterialTheme.typography.headlineMedium,
                                        color =
                                            if (projected <
                                                0.0
                                            ) {
                                                MaterialTheme.colorScheme.error
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                    )
                                }
                                if (currentBalance != null && delta != null) {
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            stringResource(R.string.current_balance),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = formatGramsCompact(currentBalance),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(Modifier.height(12.dp))
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier =
                                        Modifier
                                            .size(10.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(accent ?: MaterialTheme.colorScheme.primary),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = selectedSpool?.name.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                if (delta != null) {
                                    val effect =
                                        when (draft.kind) {
                                            AdjustmentKind.ADD -> stringResource(R.string.effect_adds, formatGramsCompact(delta))
                                            AdjustmentKind.REMOVE ->
                                                if (delta <= 0.0) {
                                                    stringResource(R.string.effect_removes, formatGramsCompact(-delta))
                                                } else {
                                                    stringResource(R.string.effect_adds, formatGramsCompact(delta))
                                                }
                                            AdjustmentKind.SET ->
                                                when {
                                                    delta > 0.0 -> stringResource(R.string.effect_adds, formatGramsCompact(delta))
                                                    delta < 0.0 -> stringResource(R.string.effect_removes, formatGramsCompact(-delta))
                                                    else -> stringResource(R.string.effect_no_change)
                                                }
                                        }
                                    Text(
                                        effect,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                            if (projected < 0.0) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = stringResource(R.string.adjustment_below_zero_warning),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        } else {
                            Text(
                                text = stringResource(R.string.adjustment_preview_prompt),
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
                                placeholder = stringResource(R.string.placeholder_notes_adjustment),
                                singleLine = false,
                                minLines = 3,
                                enabled = !saving,
                            )
                        }
                    }
                }
            }
            if (adjustmentId != null) {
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
                                stringResource(R.string.delete_this_adjustment),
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

    if (showDeleteConfirm && adjustmentId != null) {
        val deleteFailure = stringResource(R.string.delete_adjustment_failed)
        val unavailableMessage = stringResource(R.string.adjustment_unavailable)
        ConfirmDialog(
            title = stringResource(R.string.delete_adjustment_title),
            message = stringResource(R.string.delete_adjustment_message),
            confirmLabel = stringResource(R.string.delete_adjustment_confirm),
            destructive = true,
            onConfirm = {
                showDeleteConfirm = false
                saving = true
                scope.launch {
                    val result =
                        existing?.let {
                            viewModel.deleteAdjustmentRecord(it, expectedRevision = requireNotNull(draft.baseRevision))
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
            message = stringResource(R.string.discard_adjustment_message),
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
