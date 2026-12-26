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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Layers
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.spoolbook.app.R
import com.spoolbook.app.domain.effectiveMaterial
import com.spoolbook.app.domain.formatGramsCompact
import com.spoolbook.app.ui.InventoryViewModel
import com.spoolbook.app.ui.components.ConfirmDialog
import com.spoolbook.app.ui.components.EmptyState
import com.spoolbook.app.ui.components.LoadingScreen
import com.spoolbook.app.ui.components.MessageBanner
import com.spoolbook.app.ui.components.PrimaryActionButton
import com.spoolbook.app.ui.components.ScreenTopBar
import com.spoolbook.app.ui.components.SecondaryActionButton
import com.spoolbook.app.ui.components.SectionLabel
import com.spoolbook.app.ui.components.SpoolColorSwatch
import com.spoolbook.app.ui.components.SpoolPickerDialog
import com.spoolbook.app.ui.components.SpoolbookTextField
import com.spoolbook.app.ui.components.SurfaceCard
import kotlinx.coroutines.launch

@Composable
fun AmsGroupFormScreen(
    viewModel: InventoryViewModel,
    groupId: String?,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val snapshot by viewModel.inventory.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val editing = groupId != null
    var saving by remember { mutableStateOf(false) }
    var attemptedSave by remember { mutableStateOf(false) }
    var serverError by remember { mutableStateOf<String?>(null) }
    var showAddSpoolPicker by remember { mutableStateOf(false) }
    var swapIndex by remember { mutableStateOf<Int?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }

    val current =
        snapshot ?: run {
            LoadingScreen()
            return
        }
    val existing = groupId?.let { current.amsGroupsById[it] }
    if (editing && existing == null) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = { ScreenTopBar(title = stringResource(R.string.ams_edit_group), onBack = onBack) },
        ) { inner ->
            Box(modifier = Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = Icons.Outlined.Layers,
                    title = stringResource(R.string.ams_group_not_found),
                    message = stringResource(R.string.ams_group_not_found_message),
                    actionLabel = stringResource(R.string.go_back),
                    onAction = onBack,
                )
            }
        }
        return
    }

    var name by rememberSaveable(groupId) { mutableStateOf(existing?.name.orEmpty()) }
    var notes by rememberSaveable(groupId) { mutableStateOf(existing?.notes.orEmpty()) }
    var spoolIds by rememberSaveable(groupId) { mutableStateOf(existing?.spoolIds.orEmpty()) }

    val initialName = existing?.name.orEmpty()
    val initialNotes = existing?.notes.orEmpty()
    val initialSpoolIds = existing?.spoolIds.orEmpty()
    val dirty = name != initialName || notes != initialNotes || spoolIds != initialSpoolIds

    val nameError = if (name.trim().isEmpty()) stringResource(R.string.ams_group_name_error) else null
    val spoolsError = if (spoolIds.isEmpty()) stringResource(R.string.ams_group_spools_error) else null
    val hasErrors = nameError != null || spoolsError != null

    val saveFailed = stringResource(R.string.ams_save_group_failed)
    val deleteFailed = stringResource(R.string.ams_delete_group_failed)

    fun submit() {
        attemptedSave = true
        serverError = null
        if (saving || hasErrors) return
        saving = true
        scope.launch {
            val result = viewModel.saveAmsGroup(groupId, name, spoolIds, notes)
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

    val availableToAdd =
        remember(current.spoolsByName, spoolIds) {
            val used = spoolIds.toSet()
            current.spoolsByName.filter { it.archivedAt == null && it.id !in used }
        }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            ScreenTopBar(
                title = stringResource(if (editing) R.string.ams_edit_group else R.string.ams_new_group),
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
                                    else -> stringResource(R.string.ams_create_group)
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
            modifier = Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (serverError != null) {
                item { MessageBanner(serverError.orEmpty(), isError = true) }
            }
            if (attemptedSave && hasErrors) {
                item { MessageBanner(spoolsError ?: stringResource(R.string.check_fields), isError = true) }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel(stringResource(R.string.ams_group_details))
                    SurfaceCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SpoolbookTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = stringResource(R.string.ams_group_name),
                                placeholder = stringResource(R.string.ams_placeholder_group_name),
                                error = nameError.takeIf { attemptedSave },
                                enabled = !saving,
                            )
                            SpoolbookTextField(
                                value = notes,
                                onValueChange = { notes = it },
                                label = stringResource(R.string.notes_optional),
                                placeholder = stringResource(R.string.ams_placeholder_group_notes),
                                singleLine = false,
                                minLines = 2,
                                enabled = !saving,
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
                        SectionLabel(stringResource(R.string.ams_group_spools))
                        Text(
                            text = stringResource(R.string.ams_slot_count, spoolIds.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    SurfaceCard {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (spoolIds.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.ams_group_spools_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                spoolIds.forEachIndexed { index, id ->
                                    val spool = current.spoolsById[id]
                                    val remaining = current.remainingBySpoolId[id]
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "#${index + 1}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.width(26.dp),
                                        )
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
                                            val subtitle =
                                                listOfNotNull(
                                                    spool?.let(::effectiveMaterial),
                                                    remaining?.let(::formatGramsCompact),
                                                ).joinToString(" · ")
                                            if (subtitle.isNotBlank()) {
                                                Text(
                                                    text = subtitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                if (index > 0) {
                                                    val copy = spoolIds.toMutableList()
                                                    val item = copy.removeAt(index)
                                                    copy.add(index - 1, item)
                                                    spoolIds = copy
                                                }
                                            },
                                            enabled = !saving && index > 0,
                                        ) {
                                            Icon(
                                                Icons.Outlined.ArrowUpward,
                                                contentDescription = stringResource(R.string.ams_move_up),
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                if (index < spoolIds.lastIndex) {
                                                    val copy = spoolIds.toMutableList()
                                                    val item = copy.removeAt(index)
                                                    copy.add(index + 1, item)
                                                    spoolIds = copy
                                                }
                                            },
                                            enabled = !saving && index < spoolIds.lastIndex,
                                        ) {
                                            Icon(
                                                Icons.Outlined.ArrowDownward,
                                                contentDescription = stringResource(R.string.ams_move_down),
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        IconButton(
                                            onClick = { swapIndex = index },
                                            enabled = !saving,
                                        ) {
                                            Icon(
                                                Icons.Outlined.SwapHoriz,
                                                contentDescription = stringResource(R.string.ams_swap_spool),
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        IconButton(
                                            onClick = { spoolIds = spoolIds.filterIndexed { i, _ -> i != index } },
                                            enabled = !saving,
                                        ) {
                                            Icon(
                                                Icons.Outlined.Close,
                                                contentDescription = stringResource(R.string.ams_remove_spool),
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    if (index < spoolIds.lastIndex) {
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

            if (editing && groupId != null) {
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
                                text = stringResource(R.string.ams_delete_group),
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddSpoolPicker) {
        SpoolPickerDialog(
            title = stringResource(R.string.ams_add_spool),
            spools = availableToAdd,
            selectedId = null,
            remainingById = current.remainingBySpoolId,
            onSelect = { picked ->
                spoolIds = spoolIds + picked.id
                showAddSpoolPicker = false
            },
            onDismiss = { showAddSpoolPicker = false },
            emptyMessage = stringResource(R.string.ams_no_more_spools),
        )
    }

    swapIndex?.let { idx ->
        val currentId = spoolIds.getOrNull(idx)
        val otherUsed = spoolIds.filterIndexed { i, _ -> i != idx }.toSet()
        val swapChoices = current.spoolsByName.filter { (it.archivedAt == null || it.id == currentId) && it.id !in otherUsed }
        SpoolPickerDialog(
            title = stringResource(R.string.ams_swap_spool),
            spools = swapChoices,
            selectedId = currentId,
            remainingById = current.remainingBySpoolId,
            onSelect = { picked ->
                spoolIds = spoolIds.mapIndexed { i, old -> if (i == idx) picked.id else old }
                swapIndex = null
            },
            onDismiss = { swapIndex = null },
            emptyMessage = stringResource(R.string.ams_no_more_spools),
        )
    }

    if (showDeleteConfirm && groupId != null && existing != null) {
        ConfirmDialog(
            title = stringResource(R.string.ams_delete_group_title),
            message = stringResource(R.string.ams_delete_group_message, existing.name),
            confirmLabel = stringResource(R.string.delete),
            destructive = true,
            onConfirm = {
                showDeleteConfirm = false
                saving = true
                scope.launch {
                    val result = viewModel.deleteAmsGroup(groupId)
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
