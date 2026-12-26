package com.spoolbook.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.TableChart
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
import com.spoolbook.app.ui.components.ConfirmDialog
import com.spoolbook.app.ui.components.LoadingScreen
import com.spoolbook.app.ui.components.MessageBanner
import com.spoolbook.app.ui.components.PrimaryActionButton
import com.spoolbook.app.ui.components.ScreenTopBar
import com.spoolbook.app.ui.components.SecondaryActionButton
import com.spoolbook.app.ui.components.SectionLabel
import com.spoolbook.app.ui.components.SurfaceCard
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun DataBackupScreen(
    viewModel: InventoryViewModel,
    onBack: () -> Unit,
) {
    val snapshot by viewModel.inventory.collectAsStateWithLifecycle()
    val backupState by viewModel.backupUiState.collectAsStateWithLifecycle()
    val exporting = backupState.exporting
    val reading = backupState.reading
    val restoring = backupState.restoring
    val successMessage = backupState.successMessage
    val exportError = backupState.exportError
    val importError = backupState.importError

    val exportJsonLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) viewModel.startExport(uri)
        }
    val importJsonLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) viewModel.startReadBackup(uri)
        }
    val exportCsvLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
            if (uri != null) viewModel.startExportCsv(uri)
        }
    val importCsvLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) viewModel.startReadCsv(uri)
        }

    val current = snapshot
    if (current == null) {
        LoadingScreen()
        return
    }

    val busy = exporting || reading || restoring
    val dateFormatter = remember { DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.getDefault()).withZone(ZoneId.systemDefault()) }
    val pendingJson = backupState.pendingBackup?.let { it to backupState.pendingFilename }
    val pendingJsonPreview = pendingJson?.first?.preview()
    val pendingJsonDate = pendingJson?.first?.exportedAt?.let { dateFormatter.format(it) } ?: stringResource(R.string.unknown_date)
    val pendingCsv = backupState.pendingCsvImport

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.settings_data_section),
                onBack = onBack,
            )
        },
    ) { inner ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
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

            if (successMessage != null) item { MessageBanner(successMessage) }
            if (exportError != null) item { MessageBanner(exportError, isError = true) }
            if (importError != null) item { MessageBanner(importError, isError = true) }

            item {
                Spacer(Modifier.height(2.dp))
                SectionLabel(stringResource(R.string.data_json_section))
            }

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
                                exportJsonLauncher.launch("spoolbook-backup-${LocalDate.now()}.json")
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
                                importJsonLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*"))
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !busy,
                            icon = Icons.Outlined.FileUpload,
                        )
                    }
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                SectionLabel(stringResource(R.string.data_csv_section))
            }

            item {
                SurfaceCard {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                stringResource(R.string.export_csv),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Icon(
                                Icons.Outlined.TableChart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            stringResource(R.string.export_csv_description),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(14.dp))
                        PrimaryActionButton(
                            text = stringResource(if (exporting) R.string.exporting else R.string.export_csv),
                            onClick = {
                                viewModel.clearBackupMessages()
                                exportCsvLauncher.launch("spoolbook-spools-${LocalDate.now()}.csv")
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
                                stringResource(R.string.import_csv),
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
                            stringResource(R.string.import_csv_description),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(14.dp))
                        SecondaryActionButton(
                            text = stringResource(if (reading) R.string.checking else R.string.choose_csv_file),
                            onClick = {
                                viewModel.clearBackupMessages()
                                importCsvLauncher.launch(
                                    arrayOf("text/csv", "text/comma-separated-values", "application/csv", "text/plain", "*/*"),
                                )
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

    if (pendingJson != null && pendingJsonPreview != null) {
        ConfirmDialog(
            title = stringResource(R.string.replace_data_title),
            message =
                stringResource(
                    R.string.replace_data_message,
                    pendingJson.second,
                    pendingJsonDate,
                    pluralStringResource(R.plurals.spool_count, pendingJsonPreview.spoolCount, pendingJsonPreview.spoolCount),
                    pendingJsonPreview.activeSpoolCount,
                    pendingJsonPreview.archivedSpoolCount,
                    pluralStringResource(R.plurals.print_count, pendingJsonPreview.printCount, pendingJsonPreview.printCount),
                    pluralStringResource(
                        R.plurals.adjustment_count,
                        pendingJsonPreview.adjustmentCount,
                        pendingJsonPreview.adjustmentCount,
                    ),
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
            onConfirm = viewModel::restorePendingBackup,
            onDismiss = viewModel::dismissPendingBackup,
        )
    }

    if (pendingCsv != null) {
        ConfirmDialog(
            title = stringResource(R.string.import_csv_confirm_title),
            message =
                stringResource(
                    R.string.import_csv_confirm_message,
                    backupState.pendingCsvFilename,
                    pluralStringResource(R.plurals.spool_count, pendingCsv.spools.size, pendingCsv.spools.size),
                    pendingCsv.newCount,
                    pendingCsv.updateCount,
                ),
            confirmLabel =
                stringResource(
                    if (restoring) R.string.importing else R.string.import_spools,
                ),
            destructive = false,
            errorMessage = importError,
            confirmEnabled = !restoring,
            onConfirm = viewModel::confirmCsvImport,
            onDismiss = viewModel::dismissPendingCsvImport,
        )
    }
}
