package com.spoolbook.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.spoolbook.app.R
import com.spoolbook.app.backup.preview
import com.spoolbook.app.ui.InventoryViewModel
import com.spoolbook.app.ui.components.AppTab
import com.spoolbook.app.ui.components.BrandTopBar
import com.spoolbook.app.ui.components.ConfirmDialog
import com.spoolbook.app.ui.components.LoadingScreen
import com.spoolbook.app.ui.components.MessageBanner
import com.spoolbook.app.ui.components.PrimaryActionButton
import com.spoolbook.app.ui.components.SecondaryActionButton
import com.spoolbook.app.ui.components.SpoolbookBottomBar
import com.spoolbook.app.ui.components.SurfaceCard
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun BackupScreen(
    viewModel: InventoryViewModel,
    onOpenInventory: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val snapshot by viewModel.inventory.collectAsStateWithLifecycle()
    val backupState by viewModel.backupUiState.collectAsStateWithLifecycle()
    val exporting = backupState.exporting
    val reading = backupState.reading
    val restoring = backupState.restoring
    val successMessage = backupState.successMessage
    val exportError = backupState.exportError
    val importError = backupState.importError

    val exportLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) viewModel.startExport(uri)
        }
    val importLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) viewModel.startReadBackup(uri)
        }

    val current = snapshot
    if (current == null) {
        LoadingScreen()
        return
    }
    val busy = exporting || reading || restoring
    val dateFormatter = remember { DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.getDefault()).withZone(ZoneId.systemDefault()) }
    val pending = backupState.pendingBackup?.let { it to backupState.pendingFilename }
    val pendingPreview = pending?.first?.let { it.preview() }
    val pendingDate = pending?.first?.exportedAt?.let { dateFormatter.format(it) } ?: stringResource(R.string.unknown_date)

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = { BrandTopBar(onOpenSettings = onOpenSettings) },
        ) { inner ->
            LazyColumn(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(inner),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text(
                        stringResource(R.string.tab_data),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Icon(
                                Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                stringResource(R.string.data_local_notice),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            stringResource(
                                R.string.backup_summary_counts,
                                pluralStringResource(R.plurals.spool_count, current.spools.size, current.spools.size),
                                pluralStringResource(R.plurals.print_count, current.prints.size, current.prints.size),
                                pluralStringResource(R.plurals.adjustment_count, current.adjustments.size, current.adjustments.size),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (successMessage != null) item { MessageBanner(successMessage.orEmpty()) }
                if (exportError != null) item { MessageBanner(exportError.orEmpty(), isError = true) }
                if (importError != null) item { MessageBanner(importError.orEmpty(), isError = true) }
                item {
                    SurfaceCard {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    stringResource(R.string.download_backup),
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Icon(
                                    Icons.Outlined.FileDownload,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(
                                stringResource(R.string.download_backup_description),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(14.dp))
                            PrimaryActionButton(
                                text = stringResource(if (exporting) R.string.exporting else R.string.download_backup),
                                onClick = {
                                    viewModel.clearBackupMessages()
                                    exportLauncher.launch("spoolbook-backup-${LocalDate.now()}.json")
                                },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !busy,
                                icon = Icons.Outlined.FileDownload,
                            )
                        }
                    }
                }
                item {
                    SurfaceCard {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    stringResource(R.string.restore_backup),
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Icon(
                                    Icons.Outlined.FileUpload,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(
                                stringResource(R.string.restore_backup_description),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(14.dp))
                            SecondaryActionButton(
                                text = stringResource(if (reading) R.string.checking else R.string.choose_file),
                                onClick = {
                                    viewModel.clearBackupMessages()
                                    importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*"))
                                },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !busy,
                                icon = Icons.Outlined.FileUpload,
                            )
                        }
                    }
                }
            }
        }
        SpoolbookBottomBar(
            selected = AppTab.DATA,
            onSelect = {
                when (it) {
                    AppTab.INVENTORY -> onOpenInventory()
                    AppTab.HISTORY -> onOpenHistory()
                    AppTab.DATA -> Unit
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    if (pending != null && pendingPreview != null) {
        ConfirmDialog(
            title = stringResource(R.string.replace_data_title),
            message =
                stringResource(
                    R.string.replace_data_message,
                    pending.second.orEmpty(),
                    pendingDate,
                    pluralStringResource(R.plurals.spool_count, pendingPreview.spoolCount, pendingPreview.spoolCount),
                    pendingPreview.activeSpoolCount,
                    pendingPreview.archivedSpoolCount,
                    pluralStringResource(R.plurals.print_count, pendingPreview.printCount, pendingPreview.printCount),
                    pluralStringResource(R.plurals.adjustment_count, pendingPreview.adjustmentCount, pendingPreview.adjustmentCount),
                ),
            confirmLabel =
                stringResource(
                    when {
                        restoring -> R.string.restoring
                        importError != null -> R.string.retry_restore
                        else -> R.string.replace_and_restore
                    },
                ),
            destructive = false,
            errorMessage = importError,
            confirmEnabled = !restoring,
            onConfirm = {
                viewModel.restorePendingBackup()
            },
            onDismiss = viewModel::dismissPendingBackup,
        )
    }
}
