package com.spoolbook.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.spoolbook.app.domain.FilamentMaterial
import com.spoolbook.app.domain.InventoryConflictException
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
import java.time.Instant
import java.util.UUID

@Composable
fun SpoolFormScreen(
    viewModel: InventoryViewModel,
    spoolId: String?,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onDeleted: () -> Unit,
) {
    val snapshot by viewModel.inventory.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val saveFailure = stringResource(R.string.save_spool_failed)
    var saving by remember { mutableStateOf(false) }
    var attemptedSave by remember { mutableStateOf(false) }
    var serverError by remember { mutableStateOf<String?>(null) }
    var conflict by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    val editing = spoolId != null

    val current = snapshot
    if (current == null) {
        LoadingScreen()
        return
    }
    val existing = spoolId?.let { current.spoolsById[it] }
    if (editing && existing == null) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = { ScreenTopBar(title = stringResource(R.string.edit_spool), onBack = onBack) },
        ) { inner ->
            Box(modifier = Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = Icons.Outlined.Inventory2,
                    title = stringResource(R.string.spool_not_found),
                    message = stringResource(R.string.spool_not_found_long),
                    actionLabel = stringResource(R.string.go_back),
                    onAction = onBack,
                )
            }
        }
        return
    }

    val initialDraft =
        remember(spoolId) {
            existing?.toDraft() ?: SpoolDraft(recordId = UUID.randomUUID().toString(), createdAt = Instant.now())
        }
    var draft by rememberSaveable(spoolId, stateSaver = SpoolDraftSaver) { mutableStateOf(initialDraft) }
    var baselineDraft by rememberSaveable(spoolId, stateSaver = SpoolDraftSaver) { mutableStateOf(initialDraft) }
    val errors = draft.validate()
    val showErrors = attemptedSave
    val dirty = draft != baselineDraft
    val materialChoices: List<FilamentMaterial?> = listOf(null) + FilamentMaterial.entries

    fun reloadLatest() {
        val latest = spoolId?.let { current.spoolsById[it] } ?: return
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
            val result = viewModel.saveSpool(draft, spoolId)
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
                title = stringResource(if (editing) R.string.edit_spool else R.string.new_spool),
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
                                    else -> stringResource(R.string.add_spool)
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
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel(stringResource(R.string.spool))
                    SurfaceCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SpoolbookTextField(
                                value = draft.name,
                                onValueChange = { draft = draft.copy(name = it) },
                                label = stringResource(R.string.spool_name),
                                placeholder = stringResource(R.string.placeholder_spool_name),
                                error = errors.name.takeIf { showErrors },
                                enabled = !saving,
                            )
                            SpoolbookTextField(
                                value = draft.initialWeightG,
                                onValueChange = { draft = draft.copy(initialWeightG = it) },
                                label = stringResource(R.string.starting_weight_g),
                                placeholder = "1000",
                                error = errors.initialWeightG.takeIf { showErrors },
                                enabled = !saving,
                                keyboardType = KeyboardType.Decimal,
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = stringResource(R.string.material),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    materialChoices.forEach { material ->
                                        FilterChipButton(
                                            label =
                                                if (material ==
                                                    null
                                                ) {
                                                    stringResource(R.string.unspecified)
                                                } else if (material ==
                                                    FilamentMaterial.OTHER
                                                ) {
                                                    stringResource(R.string.other_material)
                                                } else {
                                                    material.label
                                                },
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
                                    label = stringResource(R.string.custom_material),
                                    placeholder = stringResource(R.string.placeholder_custom_material),
                                    error = errors.customMaterial.takeIf { showErrors },
                                    enabled = !saving,
                                )
                            }
                            SpoolbookTextField(
                                value = draft.color,
                                onValueChange = { draft = draft.copy(color = it) },
                                label = stringResource(R.string.color_optional),
                                placeholder = "#2F7D5B",
                                error = errors.color.takeIf { showErrors },
                                enabled = !saving,
                            )
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel(stringResource(R.string.purchase_details))
                    SurfaceCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SpoolbookTextField(
                                value = draft.brand,
                                onValueChange = { draft = draft.copy(brand = it) },
                                label = stringResource(R.string.brand_optional),
                                placeholder = stringResource(R.string.placeholder_brand),
                                enabled = !saving,
                            )
                            OptionalDatePickerField(
                                label = stringResource(R.string.purchase_date_optional),
                                date = draft.purchaseDate,
                                onDateSelected = { if (!saving) draft = draft.copy(purchaseDate = it) },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = stringResource(R.string.not_set),
                            )
                            if (draft.purchaseDate != null) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    TextButton(onClick = { if (!saving) draft = draft.copy(purchaseDate = null) }, enabled = !saving) {
                                        Text(stringResource(R.string.clear_purchase_date))
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                SpoolbookTextField(
                                    value = draft.purchasePrice,
                                    onValueChange = { draft = draft.copy(purchasePrice = it) },
                                    label = stringResource(R.string.price_optional),
                                    placeholder = "0.00",
                                    error = errors.purchasePrice.takeIf { showErrors },
                                    enabled = !saving,
                                    keyboardType = KeyboardType.Decimal,
                                    modifier = Modifier.weight(1f),
                                )
                                SpoolbookTextField(
                                    value = draft.purchaseCurrency,
                                    onValueChange = { draft = draft.copy(purchaseCurrency = it) },
                                    label = stringResource(R.string.currency),
                                    placeholder = "HKD",
                                    enabled = !saving,
                                    modifier = Modifier.weight(0.7f),
                                )
                            }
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
                                placeholder = stringResource(R.string.placeholder_notes_spool),
                                singleLine = false,
                                minLines = 3,
                                enabled = !saving,
                            )
                        }
                    }
                }
            }
            if (spoolId != null) {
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
                                text = stringResource(R.string.delete_this_spool),
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm && spoolId != null && existing != null) {
        val deleteFailure = stringResource(R.string.delete_spool_failed)
        ConfirmDialog(
            title = stringResource(R.string.delete_spool_permanent),
            message = stringResource(R.string.delete_spool_permanent_message, existing.name),
            confirmLabel = stringResource(R.string.delete_spool),
            destructive = true,
            onConfirm = {
                showDeleteConfirm = false
                scope.launch {
                    saving = true
                    val result = viewModel.deleteSpool(spoolId, requireNotNull(draft.baseRevision))
                    saving = false
                    result.onSuccess { onDeleted() }.onFailure {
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
            message = stringResource(R.string.discard_spool_message),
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
