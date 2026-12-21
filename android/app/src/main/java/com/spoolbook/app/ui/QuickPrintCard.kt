package com.spoolbook.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.spoolbook.app.domain.Spool
import com.spoolbook.app.domain.SpoolLedger
import com.spoolbook.app.domain.effectiveMaterial
import com.spoolbook.app.domain.formatGramsCompact
import com.spoolbook.app.domain.formatMoney
import com.spoolbook.app.domain.printTotalG
import com.spoolbook.app.domain.roundTo
import com.spoolbook.app.ui.components.ConfirmDialog
import com.spoolbook.app.ui.components.PrimaryActionButton
import com.spoolbook.app.ui.components.SpoolPickerDialog
import com.spoolbook.app.ui.components.SpoolbookTextField
import com.spoolbook.app.ui.components.SurfaceCard
import com.spoolbook.app.ui.forms.PrintDraft
import com.spoolbook.app.ui.forms.PrintErrors
import com.spoolbook.app.ui.forms.nowDraft
import com.spoolbook.app.ui.forms.parseDecimalInput
import com.spoolbook.app.ui.forms.parseWholeNumberInput
import com.spoolbook.app.ui.forms.validate
import kotlinx.coroutines.launch

@Composable
fun QuickPrintCard(
    activeSpools: List<Spool>,
    ledgerById: Map<String, SpoolLedger>,
    viewModel: InventoryViewModel,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val activeIds = activeSpools.map { it.id }
    var selectedId by rememberSaveable { mutableStateOf(activeIds.firstOrNull().orEmpty()) }
    var project by rememberSaveable { mutableStateOf("") }
    var quantity by rememberSaveable { mutableStateOf("1") }
    var grams by rememberSaveable { mutableStateOf("") }
    var errors by remember { mutableStateOf(PrintErrors()) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var feedbackIsError by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    var pendingDraft by remember { mutableStateOf<PrintDraft?>(null) }

    LaunchedEffect(activeIds) {
        if (selectedId !in activeIds) selectedId = activeIds.firstOrNull().orEmpty()
    }

    val selectedSpool = activeSpools.firstOrNull { it.id == selectedId }
    val ledger = ledgerById[selectedId]
    val remaining = ledger?.balanceG ?: selectedSpool?.initialWeightG
    val parsedQty = parseWholeNumberInput(quantity)
    val parsedGrams = parseDecimalInput(grams)
    val totalG = if (parsedQty != null && parsedQty > 0 && parsedGrams != null && parsedGrams > 0.0) {
        printTotalG(parsedQty, parsedGrams)
    } else null
    val projected = if (totalG != null && remaining != null) roundTo(remaining - totalG, 2) else null
    val belowZero = projected != null && projected < 0.0
    val estimatedCost = if (totalG != null && selectedSpool != null) {
        selectedSpool.purchasePrice?.takeIf { selectedSpool.initialWeightG > 0.0 }?.let {
            roundTo(it * totalG / selectedSpool.initialWeightG, 4)
        }
    } else null

    val launchLog: (PrintDraft) -> Unit = { draft ->
        scope.launch {
            busy = true
            feedback = null
            val result = viewModel.logQuickPrint(draft)
            busy = false
            val saved = result.getOrNull()
            if (saved != null) {
                feedbackIsError = false
                feedback = "Logged ${formatGramsCompact(printTotalG(saved))} for ${saved.projectName}."
                project = ""
                quantity = "1"
                grams = ""
                errors = PrintErrors()
            } else {
                feedbackIsError = true
                feedback = result.exceptionOrNull()?.message ?: "The print could not be logged."
            }
        }
    }

    SurfaceCard(modifier = modifier) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text("Quick print", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(2.dp))
            Text(
                "Log a finished print and deduct the filament.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            val pickerLabel = selectedSpool?.let { spool ->
                listOfNotNull(
                    spool.name,
                    effectiveMaterial(spool),
                    remaining?.let { formatGramsCompact(it) },
                ).joinToString(" · ")
            }.orEmpty()
            com.spoolbook.app.ui.components.PickerField(
                label = "Spool",
                value = pickerLabel,
                placeholder = "Choose a spool",
                onClick = { showPicker = true },
                error = errors.spoolId,
                enabled = !busy,
            )
            Spacer(Modifier.height(12.dp))
            SpoolbookTextField(
                value = project,
                onValueChange = { project = it; feedback = null },
                label = "What did you print?",
                placeholder = "e.g. Gridfinity bins",
                error = errors.projectName,
                enabled = !busy,
            )
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SpoolbookTextField(
                    value = quantity,
                    onValueChange = { quantity = it; feedback = null },
                    label = "Quantity",
                    modifier = Modifier.weight(0.4f),
                    error = errors.quantity,
                    enabled = !busy,
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next,
                )
                SpoolbookTextField(
                    value = grams,
                    onValueChange = { grams = it; feedback = null },
                    label = "Grams per item",
                    modifier = Modifier.weight(0.6f),
                    placeholder = "e.g. 42",
                    error = errors.gramsPerItem,
                    enabled = !busy,
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                )
            }
            Spacer(Modifier.height(6.dp))
            HorizontalDivider(color = colors.outlineVariant)
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Material used", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    Text(
                        totalG?.let { formatGramsCompact(it) } ?: "—",
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Estimated cost", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    Text(
                        estimatedCost?.let { formatMoney(it, selectedSpool?.purchaseCurrency) }
                            ?: if (selectedSpool?.purchasePrice != null) "—" else "Not priced",
                        style = MaterialTheme.typography.titleLarge,
                        color = if (estimatedCost != null) colors.onSurface else colors.onSurfaceVariant,
                    )
                }
            }
            if (belowZero && projected != null) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = colors.errorContainer,
                    contentColor = colors.onErrorContainer,
                ) {
                    Text(
                        "Heads up: this print would leave the spool at ${formatGramsCompact(projected)}.",
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            feedback?.let { message ->
                Spacer(Modifier.height(10.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = if (feedbackIsError) colors.errorContainer else colors.secondaryContainer,
                    contentColor = if (feedbackIsError) colors.onErrorContainer else colors.onSecondaryContainer,
                ) {
                    Text(
                        message,
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            PrimaryActionButton(
                text = if (busy) "Logging print…" else "Log print",
                onClick = {
                    val (today, hour, minute) = nowDraft()
                    val draft = PrintDraft(
                        spoolId = selectedId,
                        projectName = project,
                        quantity = quantity,
                        gramsPerItem = grams,
                        date = today,
                        hour = hour,
                        minute = minute,
                    )
                    val validation = draft.validate()
                    errors = validation
                    feedback = null
                    if (!validation.hasErrors) {
                        val message = if (belowZero && projected != null) {
                            "This print uses ${formatGramsCompact(totalG ?: 0.0)} and would leave " +
                                "${selectedSpool?.name.orEmpty()} at ${formatGramsCompact(projected)}, below zero. Log it anyway?"
                        } else null
                        if (message != null) pendingDraft = draft else launchLog(draft)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
                icon = Icons.Outlined.Print,
            )
        }
    }

    if (showPicker) {
        SpoolPickerDialog(
            title = "Choose a spool",
            spools = activeSpools,
            selectedId = selectedId,
            remainingById = activeSpools.associate { it.id to (ledgerById[it.id]?.balanceG ?: it.initialWeightG) },
            onSelect = { spool ->
                selectedId = spool.id
                errors = errors.copy(spoolId = null)
                feedback = null
                showPicker = false
            },
            onDismiss = { showPicker = false },
        )
    }

    pendingDraft?.let { draft ->
        ConfirmDialog(
            title = "Go below zero?",
            message = "This print uses ${formatGramsCompact(totalG ?: 0.0)} and would leave " +
                "${selectedSpool?.name.orEmpty()} at ${formatGramsCompact(projected ?: 0.0)}, below zero. Log it anyway?",
            confirmLabel = "Print anyway",
            destructive = false,
            onConfirm = {
                pendingDraft = null
                launchLog(draft)
            },
            onDismiss = { pendingDraft = null },
        )
    }
}
