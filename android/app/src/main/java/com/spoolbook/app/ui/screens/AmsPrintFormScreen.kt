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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.spoolbook.app.R
import com.spoolbook.app.domain.InventoryLimits
import com.spoolbook.app.domain.PrintRecord
import com.spoolbook.app.domain.estimatedCost
import com.spoolbook.app.domain.formatGramsCompact
import com.spoolbook.app.domain.formatPrice
import com.spoolbook.app.domain.printTotalG
import com.spoolbook.app.domain.projectBalance
import com.spoolbook.app.ui.InventoryViewModel
import com.spoolbook.app.ui.components.ConfirmDialog
import com.spoolbook.app.ui.components.DateTimeFields
import com.spoolbook.app.ui.components.EmptyState
import com.spoolbook.app.ui.components.LoadingScreen
import com.spoolbook.app.ui.components.MessageBanner
import com.spoolbook.app.ui.components.OptionPickerDialog
import com.spoolbook.app.ui.components.PickerField
import com.spoolbook.app.ui.components.PrimaryActionButton
import com.spoolbook.app.ui.components.ScreenTopBar
import com.spoolbook.app.ui.components.SecondaryActionButton
import com.spoolbook.app.ui.components.SectionLabel
import com.spoolbook.app.ui.components.SpoolColorSwatch
import com.spoolbook.app.ui.components.SpoolPickerDialog
import com.spoolbook.app.ui.components.SpoolbookTextField
import com.spoolbook.app.ui.components.SurfaceCard
import com.spoolbook.app.ui.forms.formatNumberForInput
import com.spoolbook.app.ui.forms.localDateTimeToInstant
import com.spoolbook.app.ui.forms.nowDraft
import com.spoolbook.app.ui.forms.parseDecimalInput
import com.spoolbook.app.ui.forms.parseWholeNumberInput
import com.spoolbook.app.ui.forms.toLocalParts
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate

private data class AmsSpoolRowState(
    val recordId: String? = null,
    val spoolId: String,
    val gramsPerItem: String = "",
)

@Composable
fun AmsPrintFormScreen(
    viewModel: InventoryViewModel,
    amsPrintId: String?,
    initialGroupId: String?,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val snapshot by viewModel.inventory.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val editing = amsPrintId != null

    var saving by remember { mutableStateOf(false) }
    var attemptedSave by remember { mutableStateOf(false) }
    var serverError by remember { mutableStateOf<String?>(null) }
    var showGroupPicker by remember { mutableStateOf(false) }
    var showAddSpoolPicker by remember { mutableStateOf(false) }
    var swapRowIndex by remember { mutableStateOf<Int?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }

    val current =
        snapshot ?: run {
            LoadingScreen()
            return
        }

    val existingRows = amsPrintId?.let { current.amsPrintsById[it] }.orEmpty()
    if (editing && existingRows.isEmpty()) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = { ScreenTopBar(title = stringResource(R.string.ams_edit_print), onBack = onBack) },
        ) { inner ->
            Box(modifier = Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = Icons.Outlined.Layers,
                    title = stringResource(R.string.print_not_found),
                    message = stringResource(R.string.print_not_found_message),
                    actionLabel = stringResource(R.string.go_back),
                    onAction = onBack,
                )
            }
        }
        return
    }

    val initialGroup = remember(initialGroupId, current.amsGroupsById) { initialGroupId?.let { current.amsGroupsById[it] } }
    val initialDateParts =
        remember(amsPrintId) {
            existingRows.firstOrNull()?.printedAt?.toLocalParts() ?: nowDraft()
        }

    var projectName by rememberSaveable(amsPrintId) { mutableStateOf(existingRows.firstOrNull()?.projectName.orEmpty()) }
    var quantityText by rememberSaveable(amsPrintId) { mutableStateOf(existingRows.firstOrNull()?.quantity?.toString() ?: "1") }
    var dateEpochDay by rememberSaveable(amsPrintId) { mutableStateOf(initialDateParts.first.toEpochDay()) }
    var hour by rememberSaveable(amsPrintId) { mutableIntStateOf(initialDateParts.second) }
    var minute by rememberSaveable(amsPrintId) { mutableIntStateOf(initialDateParts.third) }
    var notes by rememberSaveable(amsPrintId) { mutableStateOf(existingRows.firstOrNull()?.notes.orEmpty()) }
    var loadedGroupName by rememberSaveable(amsPrintId, initialGroupId) { mutableStateOf(initialGroup?.name.orEmpty()) }

    val initialRowsState =
        remember(amsPrintId, initialGroupId) {
            when {
                existingRows.isNotEmpty() ->
                    existingRows.map { row ->
                        AmsSpoolRowState(
                            recordId = row.id,
                            spoolId = row.spoolId,
                            gramsPerItem = formatNumberForInput(row.gramsPerItem),
                        )
                    }
                initialGroup != null ->
                    initialGroup.spoolIds
                        .filter { id -> current.spoolsById[id]?.archivedAt == null && current.spoolsById[id] != null }
                        .map { id -> AmsSpoolRowState(spoolId = id) }
                else -> emptyList()
            }
        }

    var rows by remember(amsPrintId, initialGroupId) { mutableStateOf(initialRowsState) }

    val date = LocalDate.ofEpochDay(dateEpochDay)
    val quantity = parseWholeNumberInput(quantityText)?.takeIf { it in 1..InventoryLimits.MAX_QUANTITY }
    val printedInstant =
        localDateTimeToInstant(
            date = date,
            hour = hour,
            minute = minute,
            original = existingRows.firstOrNull()?.printedAt,
        )

    val projectError = if (projectName.trim().isEmpty()) stringResource(R.string.ams_project_error) else null
    val quantityError = if (quantity == null) stringResource(R.string.ams_quantity_error) else null
    val rowErrors: List<String?> =
        rows.map { row ->
            val grams = parseDecimalInput(row.gramsPerItem)
            when {
                grams == null -> stringResource(R.string.ams_grams_error)
                grams < InventoryLimits.MIN_MEASURABLE_G -> stringResource(R.string.ams_grams_min_error)
                grams > InventoryLimits.MAX_WEIGHT_G -> stringResource(R.string.ams_grams_max_error)
                else -> null
            }
        }
    val noSpoolsError = if (rows.isEmpty()) stringResource(R.string.ams_select_spool_error) else null
    val hasErrors = projectError != null || quantityError != null || noSpoolsError != null || rowErrors.any { it != null }

    // Live per-spool projections and combined totals
    val rowTotals =
        rows.map { row ->
            val grams = parseDecimalInput(row.gramsPerItem)?.takeIf { it > 0.0 }
            if (quantity != null && grams != null) printTotalG(quantity, grams) else null
        }
    val rowProjections =
        rows.mapIndexed { idx, row ->
            val spool = current.spoolsById[row.spoolId]
            val grams = parseDecimalInput(row.gramsPerItem)?.takeIf { it > 0.0 }
            if (spool == null || quantity == null || grams == null) {
                null
            } else {
                val candidate =
                    PrintRecord(
                        id = row.recordId ?: "preview-$idx",
                        spoolId = spool.id,
                        projectName = projectName.ifBlank { "Preview" },
                        quantity = quantity,
                        gramsPerItem = grams,
                        printedAt = printedInstant,
                        createdAt = Instant.now(),
                        updatedAt = Instant.now(),
                        amsPrintId = amsPrintId,
                    )
                projectBalance(
                    spool = spool,
                    existingPrints = current.prints,
                    existingAdjustments = current.adjustments,
                    replacedPrintId = row.recordId,
                    candidatePrint = candidate,
                )
            }
        }
    val anyBelowZero = rowProjections.any { it != null && it < 0.0 }
    val combinedUsedG = rowTotals.filterNotNull().takeIf { it.isNotEmpty() }?.sum()
    val pricedRowCosts =
        rows.mapIndexedNotNull { idx, row ->
            val total = rowTotals[idx] ?: return@mapIndexedNotNull null
            val spool = current.spoolsById[row.spoolId] ?: return@mapIndexedNotNull null
            estimatedCost(spool.purchasePrice, spool.initialWeightG, total)
        }
    val combinedCostLabel =
        if (pricedRowCosts.isNotEmpty()) {
            formatPrice(pricedRowCosts.sum())
        } else if (combinedUsedG != null) {
            stringResource(R.string.not_priced)
        } else {
            "—"
        }

    val dirty =
        projectName != existingRows.firstOrNull()?.projectName.orEmpty() ||
            quantityText != (existingRows.firstOrNull()?.quantity?.toString() ?: "1") ||
            notes != existingRows.firstOrNull()?.notes.orEmpty() ||
            rows != initialRowsState

    val saveFailed = stringResource(R.string.save_print_failed)
    val deleteFailed = stringResource(R.string.delete_print_failed)

    fun submit() {
        attemptedSave = true
        serverError = null
        if (saving || hasErrors || quantity == null) return
        saving = true
        scope.launch {
            val inputs =
                rows.map { row ->
                    InventoryViewModel.AmsPrintSpoolInput(
                        recordId = row.recordId,
                        spoolId = row.spoolId,
                        gramsPerItem = requireNotNull(parseDecimalInput(row.gramsPerItem)),
                    )
                }
            val result =
                viewModel.saveAmsPrint(
                    existingAmsPrintId = amsPrintId,
                    projectName = projectName,
                    quantity = quantity,
                    printedAt = printedInstant,
                    notes = notes,
                    spools = inputs,
                )
            saving = false
            result.onSuccess { onSaved() }.onFailure { serverError = it.message ?: saveFailed }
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

    val usedSpoolIds = rows.map { it.spoolId }.toSet()
    val availableToAdd = current.spoolsByName.filter { it.archivedAt == null && it.id !in usedSpoolIds }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            ScreenTopBar(
                title = stringResource(if (editing) R.string.ams_edit_print else R.string.ams_log_print),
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
                                    else -> stringResource(R.string.ams_log_print)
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
            modifier = Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (serverError != null) {
                item { MessageBanner(serverError.orEmpty(), isError = true) }
            }
            if (attemptedSave && hasErrors) {
                item { MessageBanner(noSpoolsError ?: stringResource(R.string.check_fields), isError = true) }
            }

            if (!editing && current.amsGroups.isNotEmpty()) {
                item {
                    SurfaceCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PickerField(
                                label = stringResource(R.string.ams_load_from_group_optional),
                                value = loadedGroupName,
                                placeholder = stringResource(R.string.ams_manual_selection),
                                onClick = { showGroupPicker = true },
                                enabled = !saving,
                                leadingIcon = Icons.Outlined.Layers,
                            )
                            Text(
                                text = stringResource(R.string.ams_group_flexible_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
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
                            SpoolbookTextField(
                                value = projectName,
                                onValueChange = { projectName = it },
                                label = stringResource(R.string.project_name),
                                placeholder = stringResource(R.string.ams_placeholder_project),
                                error = projectError.takeIf { attemptedSave },
                                enabled = !saving,
                            )
                            SpoolbookTextField(
                                value = quantityText,
                                onValueChange = { quantityText = it },
                                label = stringResource(R.string.quantity),
                                placeholder = "1",
                                error = quantityError.takeIf { attemptedSave },
                                enabled = !saving,
                                keyboardType = KeyboardType.Number,
                            )
                            DateTimeFields(
                                date = date,
                                hour = hour,
                                minute = minute,
                                onDateSelected = { if (!saving) dateEpochDay = it.toEpochDay() },
                                onTimeSelected = { h, m ->
                                    if (!saving) {
                                        hour = h
                                        minute = m
                                    }
                                },
                            )
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        SectionLabel(stringResource(R.string.ams_spools_used))
                        Text(
                            text = stringResource(R.string.ams_slot_count, rows.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    SurfaceCard {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (rows.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.ams_spools_used_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                rows.forEachIndexed { index, row ->
                                    val spool = current.spoolsById[row.spoolId]
                                    val projected = rowProjections[index]
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            SpoolColorSwatch(color = spool?.color, size = 26.dp)
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = spool?.name ?: stringResource(R.string.unavailable_spool),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                val rem = current.remainingBySpoolId[row.spoolId]
                                                if (rem != null) {
                                                    Text(
                                                        text =
                                                            if (projected != null) {
                                                                "${formatGramsCompact(rem)} → ${formatGramsCompact(projected)}"
                                                            } else {
                                                                formatGramsCompact(rem)
                                                            },
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color =
                                                            if (projected != null && projected < 0.0) {
                                                                MaterialTheme.colorScheme.error
                                                            } else {
                                                                MaterialTheme.colorScheme.onSurfaceVariant
                                                            },
                                                    )
                                                }
                                            }
                                            IconButton(
                                                onClick = { swapRowIndex = index },
                                                enabled = !saving,
                                            ) {
                                                Icon(
                                                    Icons.Outlined.SwapHoriz,
                                                    contentDescription = stringResource(R.string.ams_swap_spool),
                                                    modifier = Modifier.size(19.dp),
                                                )
                                            }
                                            IconButton(
                                                onClick = { rows = rows.filterIndexed { i, _ -> i != index } },
                                                enabled = !saving,
                                            ) {
                                                Icon(
                                                    Icons.Outlined.Close,
                                                    contentDescription = stringResource(R.string.ams_remove_spool),
                                                    modifier = Modifier.size(19.dp),
                                                )
                                            }
                                        }
                                        SpoolbookTextField(
                                            value = row.gramsPerItem,
                                            onValueChange = { next ->
                                                rows =
                                                    rows.mapIndexed { i, item ->
                                                        if (i == index) item.copy(gramsPerItem = next) else item
                                                    }
                                            },
                                            label = stringResource(R.string.grams_per_item),
                                            placeholder = stringResource(R.string.placeholder_grams_per_item),
                                            error = rowErrors[index].takeIf { attemptedSave },
                                            enabled = !saving,
                                            keyboardType = KeyboardType.Decimal,
                                        )
                                    }
                                    if (index < rows.lastIndex) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    }
                                }
                            }
                            SecondaryActionButton(
                                text = stringResource(R.string.ams_add_spool),
                                onClick = { showAddSpoolPicker = true },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !saving && availableToAdd.isNotEmpty(),
                                icon = Icons.Outlined.Add,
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
                                    text = combinedUsedG?.let(::formatGramsCompact) ?: "—",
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
                                    text = combinedCostLabel,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        if (anyBelowZero) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.ams_below_zero_warning),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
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
                                value = notes,
                                onValueChange = { notes = it },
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

            if (editing && amsPrintId != null) {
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
                                stringResource(R.string.ams_delete_print),
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showGroupPicker) {
        val manualLabel = stringResource(R.string.ams_manual_selection)
        val groupOptions =
            remember(manualLabel, current.amsGroups) {
                listOf("" to manualLabel) + current.amsGroups.map { it.id to it.name }
            }
        OptionPickerDialog(
            title = stringResource(R.string.ams_load_from_group_optional),
            options = groupOptions,
            selectedValue = "",
            onSelect = { selectedGroupId ->
                val picked = current.amsGroupsById[selectedGroupId]
                if (picked != null) {
                    loadedGroupName = picked.name
                    val existingWeights = rows.associate { it.spoolId to it.gramsPerItem }
                    rows =
                        picked.spoolIds
                            .filter { id -> current.spoolsById[id]?.archivedAt == null && current.spoolsById[id] != null }
                            .map { id -> AmsSpoolRowState(spoolId = id, gramsPerItem = existingWeights[id].orEmpty()) }
                } else {
                    loadedGroupName = ""
                }
                showGroupPicker = false
            },
            onDismiss = { showGroupPicker = false },
        )
    }

    if (showAddSpoolPicker) {
        SpoolPickerDialog(
            title = stringResource(R.string.ams_add_spool),
            spools = availableToAdd,
            selectedId = null,
            remainingById = current.remainingBySpoolId,
            onSelect = { picked ->
                rows = rows + AmsSpoolRowState(spoolId = picked.id)
                showAddSpoolPicker = false
            },
            onDismiss = { showAddSpoolPicker = false },
            emptyMessage = stringResource(R.string.ams_no_more_spools),
        )
    }

    swapRowIndex?.let { idx ->
        val currentRow = rows.getOrNull(idx)
        val otherUsed = rows.filterIndexed { i, _ -> i != idx }.map { it.spoolId }.toSet()
        val swapChoices = current.spoolsByName.filter { (it.archivedAt == null || it.id == currentRow?.spoolId) && it.id !in otherUsed }
        SpoolPickerDialog(
            title = stringResource(R.string.ams_swap_spool),
            spools = swapChoices,
            selectedId = currentRow?.spoolId,
            remainingById = current.remainingBySpoolId,
            onSelect = { picked ->
                rows =
                    rows.mapIndexed { i, old ->
                        if (i == idx) old.copy(spoolId = picked.id) else old
                    }
                swapRowIndex = null
            },
            onDismiss = { swapRowIndex = null },
            emptyMessage = stringResource(R.string.ams_no_more_spools),
        )
    }

    if (showDeleteConfirm && amsPrintId != null) {
        ConfirmDialog(
            title = stringResource(R.string.ams_delete_print_title),
            message = stringResource(R.string.ams_delete_print_message),
            confirmLabel = stringResource(R.string.delete_print_confirm),
            destructive = true,
            onConfirm = {
                showDeleteConfirm = false
                saving = true
                scope.launch {
                    val result = viewModel.deleteAmsPrint(amsPrintId)
                    saving = false
                    result.onSuccess { onSaved() }.onFailure { serverError = it.message ?: deleteFailed }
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
